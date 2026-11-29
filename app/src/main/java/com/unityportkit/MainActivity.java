package com.unityportkit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.unityportkit.analyzer.AnalysisReport;
import com.unityportkit.analyzer.UnityGameAnalyzer;
import com.unityportkit.controls.ControlEditorView;
import com.unityportkit.controls.ControlItem;
import com.unityportkit.controls.ControlProfile;
import com.unityportkit.controls.GestureBridgeService;
import com.unityportkit.controls.OverlayControlService;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PICK_FOLDER = 10;
    private static final int SAVE_REPORT = 11;
    private static final int SAVE_PROFILE = 12;
    private static final int LOAD_PROFILE = 13;

    private static final int BG = 0xFF0B1421;
    private static final int PANEL = 0xFF16253A;
    private static final int MINT = 0xFF71E4C2;
    private static final int TEXT = 0xFFF3F7FC;
    private static final int MUTED = 0xFF9DADC0;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Uri selectedFolder;
    private AnalysisReport report;
    private ControlProfile controlProfile;
    private ControlEditorView editorView;
    private LinearLayout pageContainer;
    private TextView folderStatus;
    private TextView reportText;
    private TextView selectedInfo;
    private Button analyzeExportButton;
    private int currentPage = 0;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildShell();
    }

    private void buildShell() {
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);
        shell.setPadding(dp(18), dp(12), dp(18), dp(14));

        HeroArtView artwork = new HeroArtView();
        shell.addView(artwork, params(-1, dp(112)));

        TextView title = text(shell, "UNITY PORT KIT", 24, TEXT, true);
        title.setPadding(dp(2), dp(10), dp(2), 0);
        text(shell, "Анализ Unity, сенсорное управление и статистика мини-игры", 12, MUTED, false)
                .setPadding(dp(2), 0, dp(2), dp(8));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, dp(6), 0, dp(10));
        Button analyzeTab = button("АНАЛИЗ UNITY");
        Button controlsTab = button("CONTROL STUDIO");
        Button loveTab = button("ЛЮБОВЬ");
        LinearLayout.LayoutParams tab1 = new LinearLayout.LayoutParams(0, dp(44), 1);
        tab1.rightMargin = dp(4);
        nav.addView(analyzeTab, tab1);
        LinearLayout.LayoutParams tab2 = new LinearLayout.LayoutParams(0, dp(44), 1);
        tab2.leftMargin = dp(4);
        tab2.rightMargin = dp(4);
        nav.addView(controlsTab, tab2);
        LinearLayout.LayoutParams tab3 = new LinearLayout.LayoutParams(0, dp(44), 1);
        tab3.leftMargin = dp(4);
        nav.addView(loveTab, tab3);
        shell.addView(nav);

        pageContainer = new LinearLayout(this);
        pageContainer.setOrientation(LinearLayout.VERTICAL);
        shell.addView(pageContainer, new LinearLayout.LayoutParams(-1, 0, 1f));

        analyzeTab.setOnClickListener(v -> showAnalyzerPage());
        controlsTab.setOnClickListener(v -> showControlsPage());
        loveTab.setOnClickListener(v -> startActivity(new Intent(this, LoveAnalyzerActivity.class)));
        setContentView(shell);
        showAnalyzerPage();
    }

    private void showAnalyzerPage() {
        currentPage = 0;
        pageContainer.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = pageColumn();
        scroll.addView(page);
        pageContainer.addView(scroll, params(-1, -1));

        card(page, "ANALYZER", "Выбери корневую папку Windows Unity Player. Анализатор работает только на чтение и не меняет файлы игры.");
        Button pick = button("Выбрать папку игры");
        page.addView(pick, params(-1, dp(48)));
        pick.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(intent, PICK_FOLDER);
        });
        folderStatus = text(page, selectedFolder == null ? "Папка не выбрана" : "Папка выбрана — можно запускать анализ", 12, MUTED, false);
        spacer(page, 10);

        Button scan = button("Проанализировать сборку");
        page.addView(scan, params(-1, dp(48)));
        scan.setOnClickListener(v -> runScan());
        spacer(page, 10);

        reportText = text(page, report == null ? "Результаты анализа появятся здесь." : buildReportSummary(report), 12, TEXT, false);
        reportText.setPadding(dp(14), dp(14), dp(14), dp(14));
        reportText.setBackground(round(PANEL, 14));
        page.addView(reportText, params(-1, -2));

        analyzeExportButton = secondaryButton("Экспорт JSON-отчёта");
        analyzeExportButton.setEnabled(report != null);
        analyzeExportButton.setAlpha(report != null ? 1f : 0.45f);
        LinearLayout.LayoutParams exportParams = params(-1, dp(46));
        exportParams.topMargin = dp(10);
        page.addView(analyzeExportButton, exportParams);
        analyzeExportButton.setOnClickListener(v -> saveReport());
        spacer(page, 10);

        card(page, "ВАЖНО", "Анализатор определяет структуру Windows-сборки, но сам по себе не превращает её в Android APK. Для реального порта требуются Android Player, ARM64-сборки библиотек, совместимая графика и адаптация платформенных функций.");
        text(page, "Unity Port Kit • 0.5.0", 11, MUTED, false).setGravity(Gravity.CENTER);
    }

    private void showControlsPage() {
        currentPage = 1;
        pageContainer.removeAllViews();
        loadProfile();
        ScrollView scroll = new ScrollView(this);
        LinearLayout page = pageColumn();
        scroll.addView(page);
        pageContainer.addView(scroll, params(-1, -1));

        card(page, "CONTROL STUDIO", "Создай собственную раскладку: перетаскивай элементы по экрану, меняй подписи и размер, сохраняй разные профили.");
        TextView profileTitle = text(page, controlProfile.name, 16, MINT, true);
        profileTitle.setGravity(Gravity.CENTER);
        profileTitle.setPadding(0, dp(4), 0, dp(8));

        editorView = new ControlEditorView(this, controlProfile);
        editorView.setBackground(round(0xFF0F1B2B, 16));
        LinearLayout.LayoutParams editorParams = params(-1, dp(278));
        editorParams.bottomMargin = dp(8);
        page.addView(editorView, editorParams);

        selectedInfo = text(page, "Нажми элемент, чтобы выбрать его. Перетаскивай, чтобы изменить положение.", 12, MUTED, false);
        selectedInfo.setGravity(Gravity.CENTER);
        editorView.setListener(() -> refreshSelectedInfo());
        refreshSelectedInfo();

        LinearLayout row1 = actionRow(page);
        addAction(row1, "＋ Кнопка", () -> addControl(ControlItem.BUTTON));
        addAction(row1, "＋ Джойстик", () -> addControl(ControlItem.STICK));

        LinearLayout row2 = actionRow(page);
        addAction(row2, "＋ Свайп", () -> addControl(ControlItem.DRAG));
        addAction(row2, "Изменить", this::editSelected);

        LinearLayout row3 = actionRow(page);
        addAction(row3, "Удалить", this::deleteSelected);
        addAction(row3, "Имя профиля", () -> renameProfile(profileTitle));

        Button save = button("Сохранить раскладку");
        page.addView(save, params(-1, dp(48)));
        save.setOnClickListener(v -> saveProfile());

        LinearLayout row4 = actionRow(page);
        addAction(row4, "Экспорт JSON", this::exportProfile);
        addAction(row4, "Импорт JSON", this::importProfile);

        card(page, "ЗАПУСК ПАНЕЛИ", "Плавающие кнопки отправляют касания и свайпы в приложение под ними. Android попросит разрешение на показ поверх окон и включение службы специальных возможностей. Служба не читает текст или содержимое экрана.");
        Button permissions = secondaryButton("Настроить разрешения Android");
        page.addView(permissions, params(-1, dp(46)));
        permissions.setOnClickListener(v -> requestNextPermission());

        LinearLayout row5 = actionRow(page);
        addAction(row5, "Запустить панель", this::startOverlay);
        addAction(row5, "Остановить", this::stopOverlay);

        TextView note = text(page, "Примечание: кнопки создают одиночное касание, а элементы «Джойстик» и «Свайп» — ограниченный жест перетаскивания. Это сенсорные жесты Android, не аппаратные события мыши или клавиатуры.", 11, MUTED, false);
        note.setPadding(dp(4), dp(8), dp(4), dp(14));
    }

    private void runScan() {
        if (selectedFolder == null) {
            Toast.makeText(this, "Сначала выбери папку игры", Toast.LENGTH_SHORT).show();
            return;
        }
        folderStatus.setText("Анализ выполняется…");
        reportText.setText("Сканирование файлов…");
        analyzeExportButton.setEnabled(false);
        analyzeExportButton.setAlpha(0.45f);
        Uri folder = selectedFolder;
        worker.execute(() -> {
            try {
                AnalysisReport scanned = UnityGameAnalyzer.analyze(this, folder);
                runOnUiThread(() -> {
                    report = scanned;
                    folderStatus.setText("Готово: " + scanned.scannedFiles + " файлов, " + scanned.scannedDirectories + " папок");
                    reportText.setText(buildReportSummary(scanned));
                    analyzeExportButton.setEnabled(true);
                    analyzeExportButton.setAlpha(1f);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    folderStatus.setText("Ошибка анализа");
                    reportText.setText(e.getMessage() == null ? "Неизвестная ошибка" : e.getMessage());
                });
            }
        });
    }

    private String buildReportSummary(AnalysisReport r) {
        StringBuilder out = new StringBuilder();
        append(out, "Игра", r.gameName);
        append(out, "Unity", r.unityVersion);
        append(out, "Источник версии", r.unityVersionSource.isEmpty() ? "не найден" : r.unityVersionSource);
        append(out, "Backend", r.scriptingBackend);
        append(out, "Платформа", r.platformEvidence);
        append(out, "Архитектура EXE", r.executableArchitecture);
        append(out, "GameAssembly", r.gameAssemblyArchitecture);
        append(out, "UnityPlayer", r.unityPlayerArchitecture);
        append(out, "Формат IL2CPP metadata", r.il2cppMetadataFormatVersion);
        append(out, "Статус сканирования", r.scanStatus);
        append(out, "Файлы / папки / элементы", r.scannedFiles + " / " + r.scannedDirectories + " / " + r.visitedEntries);
        append(out, "Известный размер", r.knownBytesTotal + " байт");
        append(out, "Время анализа", r.scanDurationMs + " мс");
        append(out, "Графика", r.graphicsHints);
        append(out, "Папка данных", r.dataFolderPath.isEmpty() ? "не найдена" : r.dataFolderPath);
        append(out, "il2cpp_data", r.il2cppDataPath.isEmpty() ? "не найдена" : r.il2cppDataPath);
        out.append("\nНАЙДЕННЫЕ КОМПОНЕНТЫ\n");
        append(out, "UnityPlayer.dll", yes(r.hasUnityPlayer));
        append(out, "GameAssembly.dll", yes(r.hasGameAssembly));
        append(out, "global-metadata.dat", yes(r.hasGlobalMetadata));
        append(out, "Managed assemblies", yes(r.hasManagedAssemblies));
        append(out, "Addressables", yes(r.hasAddressables));
        append(out, "AssetBundles", yes(r.hasAssetBundles));
        append(out, "data.unity3d", yes(r.hasCompressedPlayerData));
        append(out, "Wwise / FMOD", yes(r.hasWwise) + " / " + yes(r.hasFmod));
        append(out, "Плагины", yes(r.hasPlugins));
        append(out, "Нечитаемые файлы", String.valueOf(r.unreadableFiles));
        append(out, "Ошибки каталогов", String.valueOf(r.failedDirectories));
        out.append("\nПРЕДУПРЕЖДЕНИЯ\n");
        if (r.warnings.isEmpty()) out.append("• Нет известных ошибок анализа\n");
        else for (String warning : r.warnings) out.append("• ").append(warning).append('\n');
        if (!r.compatibilityNotes.isEmpty()) {
            out.append("\nЗАМЕТКИ ПО СОВМЕСТИМОСТИ\n");
            for (String note : r.compatibilityNotes) out.append("• ").append(note).append('\n');
        }
        return out.toString();
    }

    private void saveReport() {
        if (report == null) return;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "unity-port-kit-report.json");
        startActivityForResult(intent, SAVE_REPORT);
    }

    private void loadProfile() {
        if (controlProfile != null) return;
        String stored = getSharedPreferences(OverlayControlService.PREFS, MODE_PRIVATE)
                .getString(OverlayControlService.PROFILE_KEY, null);
        if (stored != null) {
            try { controlProfile = ControlProfile.fromJson(stored); } catch (Exception ignored) { }
        }
        if (controlProfile == null) controlProfile = ControlProfile.createDefault();
    }

    private void saveProfile() {
        try {
            String json = controlProfile.toJson().toString();
            getSharedPreferences(OverlayControlService.PREFS, MODE_PRIVATE).edit()
                    .putString(OverlayControlService.PROFILE_KEY, json).apply();
            Toast.makeText(this, "Профиль сохранён на устройстве", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Не удалось сохранить профиль", Toast.LENGTH_LONG).show();
        }
    }

    private void addControl(String type) {
        loadProfile();
        int number = controlProfile.controls.size() + 1;
        String label = type.equals(ControlItem.STICK) ? "MOVE" : type.equals(ControlItem.DRAG) ? "LOOK" : "B" + number;
        float x = type.equals(ControlItem.STICK) ? 0.16f : type.equals(ControlItem.DRAG) ? 0.64f : 0.82f;
        float y = type.equals(ControlItem.STICK) ? 0.76f : type.equals(ControlItem.DRAG) ? 0.70f : 0.76f;
        ControlItem item = new ControlItem("control_" + System.currentTimeMillis(), label, type, x, y, 64);
        controlProfile.controls.add(item);
        if (editorView != null) editorView.invalidate();
        refreshSelectedInfo();
    }

    private void editSelected() {
        if (editorView == null || editorView.getSelected() == null) {
            Toast.makeText(this, "Сначала выбери элемент на макете", Toast.LENGTH_SHORT).show();
            return;
        }
        ControlItem item = editorView.getSelected();
        LinearLayout content = new LinearLayout(this);
        content.setPadding(dp(20), dp(8), dp(20), 0);
        content.setOrientation(LinearLayout.VERTICAL);
        EditText label = new EditText(this);
        label.setSingleLine(true);
        label.setHint("Подпись кнопки");
        label.setText(item.label);
        content.addView(label, params(-1, dp(52)));
        TextView sizeLabel = text(content, "Размер: " + item.sizeDp + " dp", 12, MUTED, false);
        SeekBar size = new SeekBar(this);
        size.setMax(136);
        size.setProgress(item.sizeDp - 44);
        content.addView(size, params(-1, dp(44)));
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                sizeLabel.setText("Размер: " + (progress + 44) + " dp");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        new AlertDialog.Builder(this).setTitle("Настроить элемент").setView(content)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Применить", (dialog, which) -> {
                    String value = label.getText().toString().trim();
                    if (!value.isEmpty()) item.label = value;
                    item.sizeDp = size.getProgress() + 44;
                    editorView.invalidate();
                    refreshSelectedInfo();
                }).show();
    }

    private void deleteSelected() {
        if (editorView == null || editorView.getSelected() == null) {
            Toast.makeText(this, "Сначала выбери элемент", Toast.LENGTH_SHORT).show();
            return;
        }
        controlProfile.controls.remove(editorView.getSelected());
        editorView = new ControlEditorView(this, controlProfile);
        editorView.setBackground(round(0xFF0F1B2B, 16));
        showControlsPage();
    }

    private void renameProfile(TextView profileTitle) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(controlProfile.name);
        new AlertDialog.Builder(this).setTitle("Название профиля").setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (d, w) -> {
                    String value = input.getText().toString().trim();
                    if (!value.isEmpty()) controlProfile.name = value;
                    profileTitle.setText(controlProfile.name);
                }).show();
    }

    private void refreshSelectedInfo() {
        if (selectedInfo == null || editorView == null) return;
        ControlItem item = editorView.getSelected();
        if (item == null) selectedInfo.setText("Выбери элемент на макете и перетащи его в нужное место.");
        else selectedInfo.setText("Выбрано: " + item.label + " • " + typeName(item.type)
                + " • X " + Math.round(item.x * 100) + "% • Y " + Math.round(item.y * 100) + "% • " + item.sizeDp + " dp");
    }

    private String typeName(String type) {
        if (ControlItem.STICK.equals(type)) return "джойстик-жест";
        if (ControlItem.DRAG.equals(type)) return "свайп";
        return "касание";
    }

    private void exportProfile() {
        saveProfile();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "unity-port-kit-controls.json");
        startActivityForResult(intent, SAVE_PROFILE);
    }

    private void importProfile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        startActivityForResult(intent, LOAD_PROFILE);
    }

    private void requestNextPermission() {
        if (!Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } else {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        }
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        String expected = new ComponentName(this, GestureBridgeService.class).flattenToString();
        for (String component : enabled.split(":")) {
            if (expected.equalsIgnoreCase(component)) return true;
        }
        return false;
    }

    private void startOverlay() {
        saveProfile();
        if (!Settings.canDrawOverlays(this)) {
            requestNextPermission();
            return;
        }
        if (!isAccessibilityEnabled()) {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Toast.makeText(this, "Включи Unity Port Kit в списке служб специальных возможностей, затем вернись сюда.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!GestureBridgeService.isReady()) {
            Toast.makeText(this, "Служба ещё подключается. Вернись на этот экран и нажми запуск снова.", Toast.LENGTH_LONG).show();
            return;
        }
        startService(new Intent(this, OverlayControlService.class));
        Toast.makeText(this, "Панель запущена. Открой игру — кнопки останутся поверх неё.", Toast.LENGTH_LONG).show();
    }

    private void stopOverlay() {
        stopService(new Intent(this, OverlayControlService.class));
        Toast.makeText(this, "Плавающая панель остановлена", Toast.LENGTH_SHORT).show();
    }

    @Override protected void onActivityResult(int request, int code, Intent data) {
        super.onActivityResult(request, code, data);
        if (code != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (request == PICK_FOLDER) {
                selectedFolder = uri;
                try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                catch (SecurityException ignored) { }
                if (folderStatus != null) folderStatus.setText("Папка выбрана — можно запускать анализ");
                report = null;
                if (analyzeExportButton != null) {
                    analyzeExportButton.setEnabled(false);
                    analyzeExportButton.setAlpha(0.45f);
                }
            } else if (request == SAVE_REPORT && report != null) {
                try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                    if (output == null) throw new IllegalStateException("Не удалось открыть файл");
                    output.write(report.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "JSON-отчёт сохранён", Toast.LENGTH_LONG).show();
            } else if (request == SAVE_PROFILE) {
                try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                    if (output == null) throw new IllegalStateException("Не удалось открыть файл");
                    output.write(controlProfile.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
                }
                Toast.makeText(this, "Раскладка экспортирована", Toast.LENGTH_LONG).show();
            } else if (request == LOAD_PROFILE) {
                StringBuilder json = new StringBuilder();
                try (InputStream input = getContentResolver().openInputStream(uri);
                     BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) json.append(line);
                }
                controlProfile = ControlProfile.fromJson(json.toString());
                saveProfile();
                showControlsPage();
                Toast.makeText(this, "Профиль импортирован", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private LinearLayout pageColumn() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, dp(4), 0, dp(10));
        return column;
    }

    private LinearLayout actionRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = params(-1, dp(44));
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(4);
        parent.addView(row, lp);
        return row;
    }

    private void addAction(LinearLayout row, String title, Runnable action) {
        Button b = secondaryButton(title);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        row.addView(b, lp);
        b.setOnClickListener(v -> action.run());
    }

    private void card(LinearLayout parent, String title, String description) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        box.setBackground(round(PANEL, 14));
        text(box, title, 14, MINT, true);
        TextView body = text(box, description, 12, MUTED, false);
        body.setPadding(0, dp(5), 0, 0);
        LinearLayout.LayoutParams lp = params(-1, -2);
        lp.bottomMargin = dp(9);
        parent.addView(box, lp);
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
        b.setTextSize(13);
        b.setTextColor(0xFF0B2020);
        b.setTypeface(null, 1);
        b.setBackground(round(MINT, 12));
        return b;
    }

    private Button secondaryButton(String title) {
        Button b = new Button(this);
        b.setText(title);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(TEXT);
        b.setBackground(round(0xFF24374F, 12));
        return b;
    }

    private void spacer(LinearLayout parent, int height) {
        parent.addView(new View(this), params(1, dp(height)));
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private android.graphics.drawable.GradientDrawable round(int color, int radius) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private static void append(StringBuilder out, String key, String value) {
        out.append(key).append(": ").append(value).append('\n');
    }

    private static String yes(boolean value) { return value ? "Да" : "не найдено"; }

    private final class HeroArtView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        HeroArtView() { super(MainActivity.this); }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            paint.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{0xFF173E56, 0xFF202B4C, 0xFF101C30}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(0, 0, w, h, dp(18), dp(18), paint);
            paint.setShader(null);

            paint.setColor(0x334FE3C0);
            paint.setStrokeWidth(dp(1));
            for (int i = 0; i < 8; i++) {
                float x = w * 0.56f + i * dp(18);
                canvas.drawLine(x, 0, x - dp(54), h, paint);
            }
            paint.setColor(0x5571B8FF);
            canvas.drawCircle(w * 0.83f, h * 0.28f, dp(38), paint);
            canvas.drawCircle(w * 0.83f, h * 0.28f, dp(25), paint);

            float cx = w * 0.37f, cy = h * 0.55f;
            Path controller = new Path();
            controller.moveTo(cx - dp(53), cy - dp(15));
            controller.quadTo(cx - dp(65), cy - dp(24), cx - dp(73), cy + dp(17));
            controller.quadTo(cx - dp(78), cy + dp(42), cx - dp(57), cy + dp(37));
            controller.lineTo(cx - dp(25), cy + dp(17));
            controller.quadTo(cx, cy + dp(28), cx + dp(25), cy + dp(17));
            controller.lineTo(cx + dp(57), cy + dp(37));
            controller.quadTo(cx + dp(78), cy + dp(42), cx + dp(73), cy + dp(17));
            controller.quadTo(cx + dp(65), cy - dp(24), cx + dp(53), cy - dp(15));
            controller.quadTo(cx, cy - dp(30), cx - dp(53), cy - dp(15));
            controller.close();
            paint.setColor(0xFF0B1828);
            canvas.drawPath(controller, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(0xFF75E7C4);
            canvas.drawPath(controller, paint);
            paint.setStyle(Paint.Style.FILL);

            paint.setColor(0xFF75E7C4);
            canvas.drawRoundRect(cx - dp(42), cy - dp(4), cx - dp(14), cy + dp(4), dp(2), dp(2), paint);
            canvas.drawRoundRect(cx - dp(31), cy - dp(15), cx - dp(25), cy + dp(15), dp(2), dp(2), paint);
            canvas.drawCircle(cx + dp(31), cy - dp(6), dp(5), paint);
            paint.setColor(0xFFFFD166);
            canvas.drawCircle(cx + dp(43), cy + dp(7), dp(5), paint);
            paint.setColor(0xFF63B8FF);
            canvas.drawCircle(cx + dp(19), cy + dp(7), dp(5), paint);

            paint.setColor(0xFFEAF7FF);
            paint.setTextSize(dp(10));
            paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
            canvas.drawText("TOUCH • MAP • PLAY", w * 0.64f, h * 0.83f, paint);
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
    }
}
