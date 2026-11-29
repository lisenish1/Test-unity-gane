package com.unityportkit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.unityportkit.analyzer.AnalysisReport;
import com.unityportkit.analyzer.UnityGameAnalyzer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_FOLDER = 10, SAVE_JSON = 11;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final int bg = 0xFF101722, panel = 0xFF1B2635, mint = 0xFF70D6B3;
    private Uri selectedFolder;
    private AnalysisReport report;
    private TextView folderStatus, result;
    private Button exportButton;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        buildUi();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(28));
        scroll.addView(root);

        text(root, "ANDROID • ARM64 • UNITY TOOLS", 11, mint, true);
        text(root, "Unity Port Kit", 30, 0xFFF2F5F8, true);
        text(root, "Анализатор Windows-сборок Unity", 15, 0xFFAAB6C5, false);
        spacer(root, 18);
        card(root, "1. Выбрать игру", "Нужна корневая папка Windows Player: EXE, UnityPlayer.dll и папка *_Data.");
        Button pick = button("Выбрать папку игры");
        root.addView(pick, params(-1, 52));
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, PICK_FOLDER);
        });
        folderStatus = text(root, "Папка ещё не выбрана", 13, 0xFFAAB6C5, false);
        spacer(root, 14);
        card(root, "2. Анализ", "Проверяем Unity, Mono/IL2CPP, Addressables, AssetBundles, Wwise, FMOD и системы ввода.");
        Button scan = button("Проанализировать игру");
        root.addView(scan, params(-1, 52));
        scan.setOnClickListener(v -> runScan());
        spacer(root, 14);
        card(root, "3. Результат", "Отчёт помогает определить структуру сборки. Он не гарантирует совместимость с Android.");
        result = text(root, "Здесь появятся результаты анализа.", 13, 0xFFF2F5F8, false);
        result.setPadding(dp(14), dp(14), dp(14), dp(14));
        result.setBackground(round(panel, 14));
        exportButton = button("Экспортировать JSON");
        exportButton.setEnabled(false);
        exportButton.setAlpha(.45f);
        LinearLayout.LayoutParams ep = params(-1, 50);
        ep.topMargin = dp(10);
        root.addView(exportButton, ep);
        exportButton.setOnClickListener(v -> saveReport());
        spacer(root, 16);
        card(root, "Сенсорная мышь • демо", "Тачпад показывает координаты касаний внутри приложения. Передача событий в другие игры пока не реализована.");
        Button touch = button("Открыть тест тачпада");
        root.addView(touch, params(-1, 50));
        touch.setOnClickListener(v -> showTouchpad());
        spacer(root, 20);
        TextView footer = text(root, "v0.3.0 • Только чтение • Файлы игры не изменяются", 11, 0xFFAAB6C5, false);
        footer.setGravity(Gravity.CENTER);
        setContentView(scroll);
    }

    private void runScan() {
        if (selectedFolder == null) {
            Toast.makeText(this, "Сначала выбери папку игры", Toast.LENGTH_SHORT).show();
            return;
        }
        folderStatus.setText("Анализ выполняется…");
        result.setText("Сканирование файлов…");
        exportButton.setEnabled(false);
        exportButton.setAlpha(.45f);
        worker.execute(() -> {
            try {
                AnalysisReport r = UnityGameAnalyzer.analyze(this, selectedFolder);
                runOnUiThread(() -> showReport(r));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    folderStatus.setText("Ошибка анализа");
                    result.setText(e.getMessage() == null ? "Неизвестная ошибка" : e.getMessage());
                });
            }
        });
    }

    private void showReport(AnalysisReport r) {
        lastReport = r;
        statusText.setText("Анализ завершён • " + r.scannedFiles + " файлов • " + r.scannedDirectories + " папок");
        StringBuilder out = new StringBuilder();
        line(out, "Игра", r.gameName);
        line(out, "Версия Unity", r.unityVersion);
        line(out, "Источник версии", r.unityVersionSource.isEmpty() ? "не найден" : r.unityVersionSource);
        line(out, "Backend", r.scriptingBackend);
        line(out, "Платформа", r.platformEvidence);
        line(out, "Архитектура EXE", r.executableArchitecture);
        line(out, "Архитектура GameAssembly", r.gameAssemblyArchitecture);
        line(out, "Архитектура UnityPlayer", r.unityPlayerArchitecture);
        line(out, "Версия формата IL2CPP metadata", r.il2cppMetadataFormatVersion);
        line(out, "Статус обхода", r.scanStatus);
        line(out, "Файлы / каталоги / элементы", r.scannedFiles + " / " + r.scannedDirectories + " / " + r.visitedEntries);
        line(out, "Известный размер", r.knownBytesTotal + " байт");
        line(out, "Время анализа", r.scanDurationMs + " мс");
        line(out, "Графика", r.graphicsHints);
        line(out, "Папка данных", r.dataFolderPath.isEmpty() ? "не найдена" : r.dataFolderPath);
        line(out, "il2cpp_data", r.il2cppDataPath.isEmpty() ? "не найдена" : r.il2cppDataPath);
        out.append("\nОБНАРУЖЕНО\n");
        line(out, "UnityPlayer.dll", yesNo(r.hasUnityPlayer));
        line(out, "GameAssembly.dll", yesNo(r.hasGameAssembly));
        line(out, "global-metadata.dat", yesNo(r.hasGlobalMetadata));
        line(out, "Managed assemblies", yesNo(r.hasManagedAssemblies));
        line(out, "Addressables", yesNo(r.hasAddressables));
        line(out, "AssetBundles", yesNo(r.hasAssetBundles));
        line(out, "data.unity3d / compressed player data", yesNo(r.hasCompressedPlayerData));
        line(out, "Wwise", yesNo(r.hasWwise));
        line(out, "FMOD", yesNo(r.hasFmod));
        line(out, "Plugins", yesNo(r.hasPlugins));
        line(out, "Input System marker", yesNo(r.hasNewInputSystem));
        line(out, "Legacy Input marker", yesNo(r.hasLegacyInput));
        line(out, "PE files", String.valueOf(r.peFilesTotal));
        line(out, "Native binary files", String.valueOf(r.nativeBinaryFilesTotal));
        line(out, "Unreadable files", String.valueOf(r.unreadableFiles));
        line(out, "Directory errors", String.valueOf(r.failedDirectories));
        if (!r.unityVersionCandidates.isEmpty()) {
            out.append("\nUNITY VERSION CANDIDATES\n");
            for (String item : r.unityVersionCandidates) out.append("• ").append(item).append('\n');
        }
        if (!r.peArchitectureCounts.isEmpty()) {
            out.append("\nPE ARCHITECTURES\n");
            for (String item : r.peArchitectureCounts) out.append("• ").append(item).append('\n');
        }
        if (!r.nativePluginDirectories.isEmpty()) {
            out.append("\nPLUGIN DIRECTORIES\n");
            for (String item : r.nativePluginDirectories) out.append("• ").append(item).append('\n');
        }
        if (!r.dataContainers.isEmpty()) {
            out.append("\nDATA CONTAINERS\n");
            for (String item : r.dataContainers) out.append("• ").append(item).append('\n');
        }
        if (!r.nativeBinaries.isEmpty()) {
            out.append("\nNATIVE BINARIES (first 25)\n");
            int count = Math.min(25, r.nativeBinaries.size());
            for (int i = 0; i < count; i++) {
                AnalysisReport.NativeBinary binary = r.nativeBinaries.get(i);
                out.append("• ").append(binary.path).append(" — ").append(binary.architecture)
                        .append(" — ").append(binary.kind).append('\n');
            }
            if (r.nativeListTruncated) out.append("… list capped; total: ").append(r.nativeBinaryFilesTotal).append('\n');
        }
        if (!r.fileExtensionCounts.isEmpty()) {
            out.append("\nFILE EXTENSIONS\n");
            int count = Math.min(15, r.fileExtensionCounts.size());
            for (int i = 0; i < count; i++) out.append("• ").append(r.fileExtensionCounts.get(i)).append('\n');
        }
        if (!r.topLevelEntries.isEmpty()) {
            out.append("\nSELECTED FOLDER CONTENTS\n");
            for (String item : r.topLevelEntries) out.append("• ").append(item).append('\n');
        }
        if (!r.compatibilityNotes.isEmpty()) {
            out.append("\nCOMPATIBILITY NOTES\n");
            for (String item : r.compatibilityNotes) out.append("• ").append(item).append('\n');
        }
        out.append("\nWARNINGS\n");
        if (r.warnings.isEmpty()) out.append("• Нет известных ошибок анализа\n");
        else for (String item : r.warnings) out.append("• ").append(item).append('\n');
        out.append("\nEVIDENCE\n");
        for (String item : r.evidence) out.append("• ").append(item).append('\n');
        reportText.setText(out.toString());
        exportButton.setEnabled(true);
        exportButton.setAlpha(1f);
    }

    private void saveReport() {
        if (report == null) return;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "unity-port-kit-report.json");
        startActivityForResult(i, SAVE_JSON);
    }

    @Override protected void onActivityResult(int request, int code, Intent data) {
        super.onActivityResult(request, code, data);
        if (code != RESULT_OK || data == null || data.getData() == null) return;
        if (request == PICK_FOLDER) {
            selectedFolder = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(selectedFolder, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) { }
            folderStatus.setText("Папка выбрана. Запусти анализ.");
            report = null;
            exportButton.setEnabled(false);
            exportButton.setAlpha(.45f);
        } else if (request == SAVE_JSON && report != null) {
            try (java.io.OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                if (out == null) throw new IllegalStateException("Не удалось открыть файл");
                out.write(report.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, "JSON сохранён", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Ошибка сохранения: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showTouchpad() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));
        TextView note = new TextView(this);
        note.setText("Демо: палец перемещает точку и обновляет координаты.");
        box.addView(note);
        TextView coords = new TextView(this);
        coords.setTextColor(0xFF202A34);
        coords.setPadding(0, dp(10), 0, dp(10));
        PadView pad = new PadView();
        pad.listener = (x, y) -> coords.setText("X: " + x + "  Y: " + y);
        box.addView(pad, params(-1, 220));
        box.addView(coords);
        new AlertDialog.Builder(this).setTitle("Тест сенсорной мыши").setView(box)
            .setPositiveButton("Закрыть", null).show();
    }

    private interface PadListener { void moved(int x, int y); }
    private class PadView extends View {
        final Paint paint = new Paint(3);
        float x = .5f, y = .5f;
        PadListener listener;
        PadView() { super(MainActivity.this); setBackground(round(0xFF26364A, 14)); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            paint.setColor(0xFF8EA4B8);
            c.drawLine(getWidth()/2f, dp(8), getWidth()/2f, getHeight()-dp(8), paint);
            c.drawLine(dp(8), getHeight()/2f, getWidth()-dp(8), getHeight()/2f, paint);
            paint.setColor(mint);
            c.drawCircle(x*getWidth(), y*getHeight(), dp(10), paint);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_POINTER_DOWN) {
                x = Math.max(0, Math.min(1, e.getX()/Math.max(1, getWidth())));
                y = Math.max(0, Math.min(1, e.getY()/Math.max(1, getHeight())));
                if (listener != null) listener.moved(Math.round(x*1000), Math.round(y*1000));
                invalidate();
            }
            return true;
        }
    }

    private void card(LinearLayout root, String title, String description) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(13), dp(14), dp(13));
        box.setBackground(round(panel, 14));
        TextView h = text(box, title, 16, 0xFFF2F5F8, true);
        TextView d = text(box, description, 12, 0xFFAAB6C5, false);
        LinearLayout.LayoutParams p = params(-1, -2);
        p.topMargin = dp(5);
        d.setLayoutParams(p);
        root.addView(box, params(-1, -2));
        spacer(root, 9);
    }

    private TextView text(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, 1);
        parent.addView(t, params(-1, -2));
        return t;
    }

    private Button button(String title) {
        Button b = new Button(this);
        b.setText(title);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(0xFF10201C);
        b.setBackground(round(mint, 13));
        return b;
    }

    private void spacer(LinearLayout root, int heightDp) { root.addView(new View(this), params(1, dp(heightDp))); }
    private LinearLayout.LayoutParams params(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private android.graphics.drawable.GradientDrawable round(int color, int radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    private static String yes(boolean value) { return value ? "Да" : "не найдено"; }
    private static void line(StringBuilder b, String key, String value) {
        b.append(key).append(": ").append(value).append('\n');
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
    }
}
