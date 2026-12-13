package in.kunal.osintkit;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * Records what a tool actually received, one entry per HTTP call, so the Raw tab
 * can list them separately and filter by site instead of showing one huge blob.
 *
 * <p>Bodies are capped hard: a phone has to lay this text out in a TextView, and
 * 40 KB per card is what made the Raw tab stutter.
 */
public final class RawLog {

    /** One captured request/response pair. */
    public static final class Entry {
        public final String host;
        public final String title;
        public final String status;
        public final String body;

        Entry(String host, String title, String status, String body) {
            this.host = host;
            this.title = title;
            this.status = status;
            this.body = body;
        }

        public int size() {
            return body == null ? 0 : body.length();
        }
    }

    private static final Object LOCK = new Object();
    private static final int MAX_ENTRIES = 60;
    private static final int MAX_BODY = 12_000;
    private static final int MAX_TOTAL = 240_000;

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static int total = 0;

    private RawLog() {
    }

    public static void begin() {
        synchronized (LOCK) {
            ENTRIES.clear();
            total = 0;
        }
    }

    /** Returns everything captured since {@link #begin()} and resets the log. */
    public static List<Entry> end() {
        synchronized (LOCK) {
            List<Entry> copy = new ArrayList<>(ENTRIES);
            ENTRIES.clear();
            total = 0;
            return copy;
        }
    }

    public static void request(String method, String url, int code, String body) {
        String pretty = pretty(body);
        String text = method + " " + url + "\n\n" + pretty;
        add(new Entry(hostOf(url), shortUrl(url), "HTTP " + code, text));
    }

    public static void failure(String method, String url, Exception e) {
        add(new Entry(hostOf(url), shortUrl(url), "failed",
                method + " " + url + "\n\n" + e));
    }

    public static void note(String host, String title, String body) {
        add(new Entry(host, title, "local", body));
    }

    private static void add(Entry e) {
        synchronized (LOCK) {
            if (ENTRIES.size() >= MAX_ENTRIES || total >= MAX_TOTAL) {
                return;
            }
            ENTRIES.add(e);
            total += e.size();
        }
    }

    /** All entries as one copyable text block. */
    public static String text(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            sb.append("── ").append(e.title).append("  [").append(e.status).append("]\n");
            sb.append(e.body).append("\n\n");
        }
        return sb.toString().trim();
    }

    static String hostOf(String url) {
        try {
            String h = new URL(url).getHost();
            return h == null || h.isEmpty() ? "request" : h;
        } catch (Exception e) {
            return "request";
        }
    }

    static String shortUrl(String url) {
        try {
            URL u = new URL(url);
            String path = u.getPath() == null ? "" : u.getPath();
            String q = u.getQuery() == null ? "" : "?" + u.getQuery();
            String rest = path + q;
            if (rest.length() > 46) {
                rest = rest.substring(0, 46) + "…";
            }
            String host = u.getHost() == null ? "request" : u.getHost();
            return host + rest;
        } catch (Exception e) {
            return url;
        }
    }

    /** Pretty-prints JSON when the body is JSON; otherwise returns it as-is. */
    static String pretty(String body) {
        if (body == null || body.isEmpty()) {
            return "(empty body)";
        }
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
            out = out.substring(0, MAX_BODY) + "\n… cut at " + MAX_BODY + " of "
                    + out.length() + " chars to keep the list smooth";
        }
        return out;
    }
}
