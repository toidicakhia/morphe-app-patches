package me.toidicakhia.extension.locket.debug;

import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;

/**
 * Shared log buffer for Locket Extra's debug tools.
 *
 * <p>Every line still goes to logcat under its original tag, and the latest
 * {@value #MAX_LINES} lines are also kept in memory for the "View logs" row in
 * Locket Extra. The buffer is process-local, so restarting Locket clears it.
 */
@SuppressWarnings("unused")
public final class LocketLogger {

    private static final String FALLBACK_TAG = "LocketExtra";
    private static final int MAX_LINES = 300;
    private static final Deque<String> LINES = new ArrayDeque<>();
    private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    private LocketLogger() {
    }

    public static void d(String tag, String message) {
        log('D', tag, message, null);
    }

    public static void i(String tag, String message) {
        log('I', tag, message, null);
    }

    public static void w(String tag, String message) {
        log('W', tag, message, null);
    }

    public static void w(String tag, String message, Throwable error) {
        log('W', tag, message, error);
    }

    public static void e(String tag, String message, Throwable error) {
        log('E', tag, message, error);
    }

    /** Recent lines, oldest first, for the in-app viewer. */
    public static String getLogText() {
        synchronized (LINES) {
            if (LINES.isEmpty()) {
                return "No logs yet.";
            }
            StringBuilder text = new StringBuilder();
            for (String line : LINES) {
                if (text.length() > 0) {
                    text.append('\n');
                }
                text.append(line);
            }
            return text.toString();
        }
    }

    public static void clear() {
        synchronized (LINES) {
            LINES.clear();
        }
    }

    private static void log(char level, String tag, String message, Throwable error) {
        String safeTag = tag == null || tag.isEmpty() ? FALLBACK_TAG : tag;
        String safeMessage = message == null ? "" : message;
        String line;
        synchronized (LINES) {
            line = TIME.format(new Date()) + " " + level + "/" + safeTag + ": " + safeMessage;
            if (error != null) {
                line += " (" + error + ")";
            }
            if (LINES.size() >= MAX_LINES) {
                LINES.removeFirst();
            }
            LINES.addLast(line);
        }

        switch (level) {
            case 'D':
                Log.d(safeTag, safeMessage);
                break;
            case 'W':
                if (error != null) {
                    Log.w(safeTag, safeMessage, error);
                } else {
                    Log.w(safeTag, safeMessage);
                }
                break;
            case 'E':
                if (error != null) {
                    Log.e(safeTag, safeMessage, error);
                } else {
                    Log.e(safeTag, safeMessage);
                }
                break;
            default:
                Log.i(safeTag, safeMessage);
                break;
        }
    }
}
