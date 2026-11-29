package com.unityportkit;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.unityportkit.love.LoveGridScanner;
import com.unityportkit.love.LoveStats;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class LoveAnalyzerActivity extends Activity {
    private static final int PICK_SCREENSHOT = 201;
    private static final int EXPORT_HISTORY = 202;

    private static final int BG = 0xFF201309;
    private static final int PANEL = 0xFF352113;
    private static final int GOLD = 0xFFFFC24A;
    private static final int TEXT = 0xFFFFF7EA;
    private static final int MUTED = 0xFFC9B9A3;
    private static final String PREFS = "love_analyzer";
    private static final String KEY_RESULTS = "draw_results";
    private static final String KEY_SCANS = "board_scans";

    private final ArrayList<Integer> results = new ArrayList<>();
    private final int[] currentBoard = new int[36];
    private final TextView[] numberTiles = new TextView[36];

    private TextView scanSummary;
    private TextView statsSummary;
    private TextView historySummary;
    private TextView boardHint;
    private Button recordButton;
    private boolean waitingForResult = false;
    private String lastScanLabel = "Скриншоты ещё не импортировались";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        loadResults();
        buildScreen();
        refreshAll();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(14), dp(10), dp(14), dp(12));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        Button back = secondaryButton("‹ Назад");
        header.addView(back, new LinearLayout.LayoutParams(dp(88), dp(42)));
        back.setOnClickListener(v -> finish());

        TextView title = text("ЛЮБОВЬ", 21, TEXT, true);
        title.setGravity(Gravity.CENTER);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView version = text("36", 13, GOLD, true);
        version.setGravity(Gravity.CENTER);
        header.addView(version, new LinearLayout.LayoutParams(dp(42), -2));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, dp(10), 0, dp(14));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        card(content, "АНАЛИЗ ПОЛЯ", "Импортируй полный скриншот игры. Приложение распознает 36 клеток и различит синюю заливку, зелёную заливку, зелёную рамку и белые клетки.");
        Button importButton = primaryButton("Импортировать скриншот поля");
        content.addView(importButton, params(-1, dp(48)));
        importButton.setOnClickListener(v -> pickScreenshot());

        scanSummary = text(lastScanLabel, 12, MUTED, false);
        scanSummary.setPadding(dp(4), dp(7), dp(4), dp(7));
        content.addView(scanSummary);

        GridLayout board = new GridLayout(this);
        board.setColumnCount(9);
        board.setRowCount(4);
        board.setUseDefaultMargins(false);
        board.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        for (int i = 0; i < 36; i++) {
            final int number = i + 1;
            TextView tile = new TextView(this);
            numberTiles[i] = tile;
            tile.setText(String.valueOf(number));
            tile.setTextSize(16);
            tile.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            tile.setGravity(Gravity.CENTER);
            tile.setMinHeight(dp(46));
            GridLayout.LayoutParams cell = new GridLayout.LayoutParams(
                    GridLayout.spec(i / 9, 1),
                    GridLayout.spec(i % 9, 1, 1f));
            cell.width = 0;
            cell.height = dp(48);
            cell.setMargins(dp(2), dp(2), dp(2), dp(2));
            board.addView(tile, cell);
            tile.setOnClickListener(v -> {
                if (waitingForResult) recordResult(number);
            });
        }
        LinearLayout.LayoutParams boardParams = params(-1, -2);
        boardParams.topMargin = dp(2);
        boardParams.bottomMargin = dp(8);
        content.addView(board, boardParams);
        boardHint = text("Цвета клеток будут показаны после импорта. Для записи результата включи режим и нажми выпавшее число.", 11, MUTED, false);
        content.addView(boardHint);

        recordButton = primaryButton("＋ Записать результат раунда");
        LinearLayout.LayoutParams recordParams = params(-1, dp(48));
        recordParams.topMargin = dp(8);
        content.addView(recordButton, recordParams);
        recordButton.setOnClickListener(v -> {
            waitingForResult = !waitingForResult;
            recordButton.setText(waitingForResult
                    ? "РЕЖИМ ЗАПИСИ: выбери число на поле"
                    : "＋ Записать результат раунда");
            boardHint.setText(waitingForResult
                    ? "Нажми ровно одно число от 1 до 36, которое выпало в завершившемся раунде."
                    : "Режим записи выключен.");
        });

        LinearLayout historyActions = new LinearLayout(this);
        historyActions.setOrientation(LinearLayout.HORIZONTAL);
        Button undo = secondaryButton("Отменить");
        Button clear = secondaryButton("Очистить");
        Button export = secondaryButton("Экспорт JSON");
        addWeighted(historyActions, undo);
        addWeighted(historyActions, clear);
        addWeighted(historyActions, export);
        content.addView(historyActions, params(-1, dp(44)));
        undo.setOnClickListener(v -> undoLast());
        clear.setOnClickListener(v -> confirmClear());
        export.setOnClickListener(v -> exportHistory());

        card(content, "ИСТОРИЯ ВЫПАДЕНИЙ", "Частота рассчитывается только по числам, которые ты сам записал как результат завершившегося раунда.");
        historySummary = text("Пока нет записанных результатов.", 12, TEXT, false);
        historySummary.setPadding(dp(12), dp(10), dp(12), dp(10));
        historySummary.setBackground(background(PANEL, 12));
        content.addView(historySummary, params(-1, -2));

        card(content, "ЧАСТОТА ЧИСЕЛ", "Рейтинг упорядочен по исторической частоте. Он описывает прошлые записи, а не гарантирует следующее выпадение.");
        statsSummary = text("", 11, TEXT, false);
        statsSummary.setTypeface(Typeface.MONOSPACE);
        statsSummary.setPadding(dp(12), dp(10), dp(12), dp(10));
        statsSummary.setBackground(background(PANEL, 12));
        content.addView(statsSummary, params(-1, -2));

        card(content, "СТАТИСТИКА ЦВЕТОВ", "Цветовые отметки считаются отдельно по импортированным скриншотам. Их смысл в самой игре нужно интерпретировать отдельно от фактических результатов.");
        TextView footer = text(
                "При равномерном случайном выборе из 36 чисел теоретическая вероятность каждого числа в одном независимом раунде — 2,78%. Прошлые результаты сами по себе её не меняют.",
                11, GOLD, false);
        footer.setPadding(dp(4), dp(12), dp(4), dp(8));
        content.addView(footer);

        setContentView(root);
    }

    private void pickScreenshot() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, PICK_SCREENSHOT);
    }

    private void analyzeScreenshot(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IllegalStateException("Не удалось открыть изображение");
            Bitmap bitmap = BitmapFactory.decodeStream(input);
            if (bitmap == null) throw new IllegalArgumentException("Не удалось прочитать изображение");
            int[] states = LoveGridScanner.scan(bitmap);
            System.arraycopy(states, 0, currentBoard, 0, 36);
            bitmap.recycle();
            saveScan(states);
            lastScanLabel = "Распознано поле 9 × 4 • " + states.length + " клеток";
            refreshBoard();
            refreshScanSummary();
            Toast.makeText(this, "Поле распознано", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this,
                    e.getMessage() == null ? "Ошибка распознавания" : e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void recordResult(int number) {
        results.add(number);
        saveResults();
        waitingForResult = false;
        recordButton.setText("＋ Записать результат раунда");
        boardHint.setText("Записано число " + number + ". Для следующего раунда снова включи режим записи.");
        refreshStats();
        Toast.makeText(this, "Результат " + number + " сохранён", Toast.LENGTH_SHORT).show();
    }

    private void undoLast() {
        if (results.isEmpty()) {
            Toast.makeText(this, "История пока пустая", Toast.LENGTH_SHORT).show();
            return;
        }
        int removed = results.remove(results.size() - 1);
        saveResults();
        refreshStats();
        Toast.makeText(this, "Удалён последний результат: " + removed, Toast.LENGTH_SHORT).show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("Очистить историю?")
                .setMessage("Будут удалены записанные результаты выпадений. История скриншотов останется.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Очистить", (dialog, which) -> {
                    results.clear();
                    saveResults();
                    refreshStats();
                })
                .show();
    }

    private void exportHistory() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "love-game-history.json");
        startActivityForResult(intent, EXPORT_HISTORY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == PICK_SCREENSHOT) {
            analyzeScreenshot(uri);
        } else if (requestCode == EXPORT_HISTORY) {
            try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) throw new IllegalStateException("Не удалось создать файл");
                JSONObject root = new JSONObject();
                JSONArray values = new JSONArray();
                for (Integer value : results) values.put(value);
                root.put("game", "VK Любовь");
                root.put("results", values);
                root.put("scans", getScans());
                output.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                Toast.makeText(this, "История экспортирована", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Ошибка экспорта: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    private void loadResults() {
        results.clear();
        String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_RESULTS, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                int value = array.optInt(i, -1);
                if (value >= 1 && value <= 36) results.add(value);
            }
        } catch (Exception ignored) { }
    }

    private void saveResults() {
        JSONArray array = new JSONArray();
        for (Integer value : results) array.put(value);
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_RESULTS, array.toString()).apply();
    }

    private JSONArray getScans() {
        String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_SCANS, "[]");
        try { return new JSONArray(raw); }
        catch (Exception ignored) { return new JSONArray(); }
    }

    private void saveScan(int[] states) {
        JSONArray scans = getScans();
        if (scans.length() >= 250) scans.remove(0);
        JSONArray scan = new JSONArray();
        for (int state : states) scan.put(state);
        scans.put(scan);
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_SCANS, scans.toString()).apply();
    }

    private void refreshAll() {
        refreshBoard();
        refreshStats();
        refreshScanSummary();
    }

    private void refreshBoard() {
        for (int i = 0; i < 36; i++) {
            TextView tile = numberTiles[i];
            if (tile == null) continue;
            int state = currentBoard[i];
            int fill;
            int strokeColor;
            int strokeWidth;
            int foreground;
            if (state == LoveGridScanner.BLUE) {
                fill = 0xFF24AAE2; strokeColor = fill; strokeWidth = 1; foreground = Color.WHITE;
            } else if (state == LoveGridScanner.GREEN_FILL) {
                fill = 0xFF08C908; strokeColor = fill; strokeWidth = 1; foreground = Color.WHITE;
            } else if (state == LoveGridScanner.GREEN_OUTLINE) {
                fill = Color.WHITE; strokeColor = 0xFF08C908; strokeWidth = 3; foreground = Color.BLACK;
            } else if (state == LoveGridScanner.OTHER) {
                fill = 0xFF8D8580; strokeColor = fill; strokeWidth = 1; foreground = Color.WHITE;
            } else {
                fill = Color.WHITE; strokeColor = 0xFFE5DED4; strokeWidth = 1; foreground = Color.BLACK;
            }
            GradientDrawable shape = background(fill, 8);
            shape.setStroke(dp(strokeWidth), strokeColor);
            tile.setBackground(shape);
            tile.setTextColor(foreground);
        }
    }

    private void refreshStats() {
        int total = results.size();
        int[] all = LoveStats.counts(results);
        int[] recent10 = LoveStats.lastCounts(results, 10);
        int[] recent50 = LoveStats.lastCounts(results, 50);

        StringBuilder history = new StringBuilder();
        history.append("Всего записей: ").append(total).append("\nПоследние результаты: ");
        if (results.isEmpty()) {
            history.append("пока нет");
        } else {
            int start = Math.max(0, results.size() - 18);
            for (int i = results.size() - 1; i >= start; i--) {
                if (i < results.size() - 1) history.append("  ·  ");
                history.append(results.get(i));
            }
        }
        historySummary.setText(history.toString());

        Integer[] order = new Integer[36];
        for (int i = 0; i < 36; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> {
            int byCount = Integer.compare(all[b], all[a]);
            return byCount != 0 ? byCount : Integer.compare(a, b);
        });

        StringBuilder table = new StringBuilder();
        table.append("№   раз   вся история   10 посл.   50 посл.\n");
        table.append("----------------------------------------\n");
        for (int index : order) {
            table.append(String.format(Locale.US, "%02d  %4d    %5.1f%%      %5.1f%%    %5.1f%%\n",
                    index + 1,
                    all[index],
                    LoveStats.percent(all[index], total),
                    LoveStats.percent(recent10[index], Math.min(10, total)),
                    LoveStats.percent(recent50[index], Math.min(50, total))));
        }
        statsSummary.setText(table.toString());
    }

    private void refreshScanSummary() {
        JSONArray scans = getScans();
        int[][] counts = new int[36][5];
        for (int s = 0; s < scans.length(); s++) {
            JSONArray scan = scans.optJSONArray(s);
            if (scan == null) continue;
            for (int i = 0; i < Math.min(36, scan.length()); i++) {
                int state = scan.optInt(i, LoveGridScanner.OTHER);
                if (state >= 0 && state <= LoveGridScanner.OTHER) counts[i][state]++;
            }
        }

        StringBuilder out = new StringBuilder();
        out.append(lastScanLabel).append("\n");
        out.append("Сохранено скриншотов: ").append(scans.length()).append("\n\n");
        appendScanTop(out, counts, LoveGridScanner.BLUE, "Чаще отмечались синим", scans.length());
        appendScanTop(out, counts, LoveGridScanner.GREEN_FILL, "Чаще были с зелёной заливкой", scans.length());
        appendScanTop(out, counts, LoveGridScanner.GREEN_OUTLINE, "Чаще имели зелёную рамку", scans.length());
        scanSummary.setText(out.toString());
    }

    private void appendScanTop(StringBuilder out, int[][] counts, int state, String title, int scanTotal) {
        Integer[] order = new Integer[36];
        int total = 0;
        for (int i = 0; i < 36; i++) {
            order[i] = i;
            total += counts[i][state];
        }
        Arrays.sort(order, (a, b) -> {
            int byCount = Integer.compare(counts[b][state], counts[a][state]);
            return byCount != 0 ? byCount : Integer.compare(a, b);
        });
        out.append(title).append(": ");
        if (total == 0 || scanTotal == 0) {
            out.append("нет отметок\n");
        } else {
            int shown = 0;
            for (int index : order) {
                if (counts[index][state] == 0 || shown == 5) break;
                if (shown > 0) out.append(", ");
                out.append(index + 1).append(" (")
                        .append(String.format(Locale.US, "%.1f%%",
                                LoveStats.percent(counts[index][state], scanTotal)))
                        .append(")");
                shown++;
            }
            out.append("\n");
        }
    }

    private void card(LinearLayout parent, String title, String description) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(13), dp(11), dp(13), dp(11));
        panel.setBackground(background(PANEL, 13));
        panel.addView(text(title, 13, GOLD, true));
        TextView body = text(description, 11, MUTED, false);
        body.setPadding(0, dp(4), 0, 0);
        panel.addView(body);
        LinearLayout.LayoutParams lp = params(-1, -2);
        lp.bottomMargin = dp(8);
        parent.addView(panel, lp);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button primaryButton(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(0xFF281807);
        button.setBackground(background(GOLD, 11));
        return button;
    }

    private Button secondaryButton(String value) {
        Button button = new Button(this);
        button.setText(value);
        button.setAllCaps(false);
        button.setTextSize(11);
        button.setTextColor(TEXT);
        button.setBackground(background(0xFF49311D, 10));
        return button;
    }

    private void addWeighted(LinearLayout row, Button button) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        row.addView(button, lp);
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private GradientDrawable background(int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
