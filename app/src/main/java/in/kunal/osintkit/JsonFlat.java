package in.kunal.osintkit;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Turns an arbitrary JSON payload into flat label/value rows. */
public final class JsonFlat {

    private static final int MAX_ROWS = 150;
    private static final int MAX_DEPTH = 6;

    private JsonFlat() {
    }

    public static List<Result> rows(String body) {
        List<Result> out = new ArrayList<>();
        String text = body == null ? "" : body.trim();
        if (text.isEmpty()) {
            out.add(new Result("Body", "(empty)", Result.WARN));
            return out;
        }
        Object parsed = null;
        try {
            if (text.startsWith("{")) {
                parsed = new JSONObject(text);
            } else if (text.startsWith("[")) {
                parsed = new JSONArray(text);
            }
        } catch (Exception ignored) {
            parsed = null;
        }
        if (parsed == null) {
            String preview = text.length() > 900 ? text.substring(0, 900) + "…" : text;
            out.add(new Result("Not JSON — body", preview, Result.WARN));
            return out;
        }
        walk("", parsed, out, 0);
        return out;
    }

    private static void walk(String prefix, Object value, List<Result> out, int depth) {
        if (out.size() >= MAX_ROWS || depth > MAX_DEPTH) {
            return;
        }
        if (value instanceof JSONObject) {
            JSONObject o = (JSONObject) value;
            if (o.length() == 0) {
                out.add(new Result(prefix.isEmpty() ? "value" : prefix, "(empty object)", Result.INFO));
                return;
            }
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String k = it.next();
                walk(prefix.isEmpty() ? k : prefix + " › " + k, o.opt(k), out, depth + 1);
            }
        } else if (value instanceof JSONArray) {
            JSONArray a = (JSONArray) value;
            if (a.length() == 0) {
                out.add(new Result(prefix, "(empty list)", Result.INFO));
                return;
            }
            int limit = Math.min(a.length(), 12);
            for (int i = 0; i < limit; i++) {
                walk(prefix + " #" + (i + 1), a.opt(i), out, depth + 1);
            }
            if (a.length() > limit) {
                out.add(new Result(prefix, "+" + (a.length() - limit) + " more", Result.INFO));
            }
        } else {
            String s = value == null || "null".equals(String.valueOf(value))
                    ? "-" : String.valueOf(value);
            String low = prefix.toLowerCase();
            int kind = Result.INFO;
            if (prefix.contains("\u274C") || low.contains("error")) {
                kind = Result.BAD;
            } else if (prefix.contains("\u2705") || low.contains("success")) {
                kind = "false".equalsIgnoreCase(s) ? Result.BAD : Result.OK;
            }
            out.add(new Result(prefix, s, kind));
        }
    }
}
