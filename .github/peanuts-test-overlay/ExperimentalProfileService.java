package dev.nxnative.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.PowerManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Test-build-only workflow: builds a device-local provisional profile for an
 * extracted NVN dump. It shares the :pack process with PackService so embedded
 * CPython and the native packer are never loaded into the launcher or game process.
 */
public final class ExperimentalProfileService extends Service {
    static final String ACTION_CREATE = "dev.nxnative.android.experimental.CREATE";
    static final String ACTION_DONE = "dev.nxnative.android.experimental.DONE";
    static final String EXTRA_DUMP = "dump";
    static final String EXTRA_TITLE_ID = "title_id";
    static final String EXTRA_NAME = "name";

    private static final String TAG = "nx-experimental-profile";
    private static final String CHANNEL = "experimental-profile";
    private static final int NOTIFICATION_ID = 78;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile boolean running;
    private PowerManager.WakeLock wake;

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "Experimental game profiles", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Analysing an extracted game to create a provisional profile");
            manager.createNotificationChannel(channel);
        }
        PowerManager pm = getSystemService(PowerManager.class);
        if (pm != null) {
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nxnative:experimental-profile");
            wake.setReferenceCounted(false);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || !ACTION_CREATE.equals(intent.getAction())) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (running) return START_NOT_STICKY;
        String dump = intent.getStringExtra(EXTRA_DUMP);
        String titleId = intent.getStringExtra(EXTRA_TITLE_ID);
        String name = intent.getStringExtra(EXTRA_NAME);
        if (dump == null || titleId == null || !titleId.matches("[0-9A-Fa-f]{16}")) {
            finish(startId, false, titleId, dump, "The selected dump or title ID is invalid.");
            return START_NOT_STICKY;
        }
        running = true;
        startForeground(NOTIFICATION_ID, notification("Analysing " + (name == null ? titleId : name),
                "Reading game modules and generating a provisional profile"));
        worker.execute(() -> create(startId, new File(dump), titleId.toUpperCase(java.util.Locale.ROOT), name));
        return START_NOT_STICKY;
    }

    private void create(int startId, File dump, String titleId, String name) {
        boolean ok = false;
        String message = null;
        PowerManager.WakeLock lock = wake;
        try {
            if (lock != null) lock.acquire(30 * 60_000L);
            if (!dump.isDirectory()) throw new IllegalArgumentException("The selected game folder is no longer available.");
            File profileRoot = new File(getFilesDir(), "experimental-profiles");
            profileRoot.mkdirs();
            File log = new File(getFilesDir(), "experimental-profiles/" + titleId + ".log");
            log.getParentFile().mkdirs();

            PackEngine engine = PackEngine.create(this);
            if (engine.simulated()) {
                throw new IllegalStateException("This test APK was built with the simulated packer. Rebuild it with the native pack engine.");
            }
            String pyLib = ((dalvik.system.BaseDexClassLoader) getClassLoader()).findLibrary("python3.14");
            PackEngine.setenv("DM_GAMES_DIR", profileRoot.getPath());
            PackEngine.setenv("DM_GAMES_FIRST", "1");
            PackEngine.setenv("DM_GAME", titleId);
            PackEngine.setenv("J", "1");
            PackEngine.setenv("TMPDIR", getCacheDir().getPath());
            PackEngine.setenv("LD_LIBRARY_PATH", pyLib == null ? "" : new File(pyLib).getParent());

            Log.i(TAG, "creating provisional profile for " + titleId + " from " + dump);
            int code = engine.run("peanuts/scripts/experimental_profile.py",
                    new String[] {dump.getPath(), profileRoot.getPath(), titleId, name == null ? dump.getName() : name},
                    log.getPath());
            if (code != 0) {
                throw new IllegalStateException("The profile generator stopped (code " + code + "). Open the details log: " + log.getPath());
            }
            File created = new File(profileRoot, titleId + "/profile.bin");
            if (!created.isFile() || created.length() < 64) {
                throw new IllegalStateException("The generator did not create a valid runtime profile. Details: " + log.getPath());
            }
            Profile.setDynamicRoot(profileRoot);   // :pack may already have cached the built-in profile table
            ok = true;
            message = "Created an experimental profile for " + titleId + ". The game has not been tested yet.";
        } catch (Throwable e) {
            message = e.getMessage() == null ? e.toString() : e.getMessage();
            Log.e(TAG, "provisional profile failed for " + titleId, e);
        } finally {
            if (lock != null && lock.isHeld()) lock.release();
            finish(startId, ok, titleId, dump.getPath(), message);
        }
    }

    private Notification notification(String title, String text) {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(this, 78, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(tap)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build();
    }

    private void finish(int startId, boolean ok, String titleId, String dump, String message) {
        running = false;
        Intent done = new Intent(ACTION_DONE).setPackage(getPackageName())
                .putExtra("ok", ok)
                .putExtra(EXTRA_TITLE_ID, titleId == null ? "" : titleId)
                .putExtra(EXTRA_DUMP, dump == null ? "" : dump)
                .putExtra("message", message == null ? "" : message);
        sendBroadcast(done);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, notification(ok ? "Experimental profile ready" : "Experimental profile failed",
                    ok ? "Tap to return to the game library" : "Open the app to read the error"));
        }
        stopForeground(STOP_FOREGROUND_DETACH);
        stopSelf(startId);
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}
