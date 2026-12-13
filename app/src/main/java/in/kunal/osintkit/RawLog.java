package in.kunal.osintkit;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Records everything a tool actually received — every HTTP request, its status and
 * body, plus tool notes — so the Raw tab can show the real payload instead of a
 * friendly summary. Written from worker threads, read once when a run finishes.
 */
public final class RawLog {

    private static final Object LOCK = new Object();
    private static final int MAX_CHARS = 500_000;
    private static final int MAX_BODY = 40_000;

    private static StringBuilder buffer = new StringBuilder();

    private RawLog() {
    }

    public static void begin() {
        synchronized (LOCK) {
            buffer = new StringBuilder();
        }
    }

    public static String end() {
        synchronized (LOCK) {
            String s = buffer.toString().trim();
            buffer = new StringBuilder();
            return s.isEmpty() ? "(this tool made no network calls)" : s;
        }
    }

    public static void add(String text) {
        if (text == null) {
            return;
        }
        synchronized (LOCK) {
            if (buffer.length() > MAX_CHARS) {
                return;
            }
            buffer.append(text).append('\n');
        }
    }

    public static void note(String label, String value) {
        add(label + ": " + (value == null ? "-" : value));
    }

    public static void request(String method, String url, int code, String body) {
        StringBuilder sb = new StringBuilder();
        sb.append("── ").append(method).append(' ').append(url).append('\n');
        sb.append("   HTTP ").append(code).append('\n');
        if (body != null && !body.isEmpty()) {
            sb.append(pretty(body)).append('\n');
        }
        sb.append('\n');
        add(sb.toString());
    }

    public static void failure(String method, String url, Exception e) {
        add("── " + method + " " + url + "\n   FAILED: " + e + "\n");
    }

    /** Pretty-prints JSON when the body is JSON; otherwise returns it as-is. */
    static String pretty(String body) {
        String trimmed = body.trim();
        String out = body;
        try {
            if (trimmed.startsWith("{")) {
                out = new JSONObject(trimmed).toString(2);
            } else if (trimmed.startsWith("[")) {
                out = new JSONArray(trimmed).toString(2);
            }
        } catch (Exception ignored) {
            out = body;
        }
        if (out.length() > MAX_BODY) {
            out = out.substring(0, MAX_BODY) + "\n… truncated (" + out.length() + " chars total)";
        }
        return out;
    }
}
