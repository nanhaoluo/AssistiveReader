package top.cartol.ecochain.reader.history;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ReadingHistoryStore {
    private static final String PREFS = "reader_history";
    private static final String KEY_PREFIX = "record_";
    private static final int MAX_RECORDS = 10;
    private static final String SEP = "\u001F";

    private final SharedPreferences preferences;
    private final SimpleDateFormat formatter = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);

    public ReadingHistoryStore(Context context) {
        this.preferences = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void save(String scene, double confidence, String text) {
        String safeText = sanitize(text);
        if (safeText.isEmpty()) {
            return;
        }
        SharedPreferences.Editor editor = preferences.edit();
        for (int i = MAX_RECORDS - 1; i > 0; i--) {
            String previous = preferences.getString(KEY_PREFIX + (i - 1), "");
            editor.putString(KEY_PREFIX + i, previous);
        }
        String record = formatter.format(new Date()) + SEP + sanitize(scene) + SEP +
                String.format(Locale.US, "%.2f", confidence) + SEP + safeText;
        editor.putString(KEY_PREFIX + 0, record);
        editor.apply();
    }

    public List<String> getRecentDisplayLines(int limit) {
        List<String> lines = new ArrayList<>();
        int count = Math.min(limit, MAX_RECORDS);
        for (int i = 0; i < count; i++) {
            String record = preferences.getString(KEY_PREFIX + i, "");
            if (record == null || record.isEmpty()) {
                continue;
            }
            String[] parts = record.split(SEP, 4);
            if (parts.length < 4) {
                continue;
            }
            lines.add((lines.size() + 1) + ". " + parts[0] + " | " + parts[1] +
                    " | " + parts[2] + "\n" + parts[3]);
        }
        return lines;
    }

    private String sanitize(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replace(SEP, " ")
                .replace('\n', ' ')
                .replace('\r', ' ')
                .replaceAll("[ \\t]+", " ")
                .trim();
        if (cleaned.length() > 160) {
            return cleaned.substring(0, 160) + "...";
        }
        return cleaned;
    }
}
