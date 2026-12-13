package in.kunal.osintkit.modules;

import android.content.Context;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.Result;

/**
 * Tries every common encoding at once and shows whatever decodes cleanly:
 * JWT, Base64, hex, URL, HTML entities, ROT13, binary and unicode escapes.
 */
public final class Decoder {

    private static final int MAX_SHOW = 1600;

    private Decoder() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String text = input.trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Paste something to decode.");
        }

        List<Result> out = new ArrayList<>();
        out.add(new Result("Input", text.length() + " chars", Result.INFO));

        jwt(text, out);
        base64(text, out);
        hex(text, out);
        url(text, out);
        html(text, out);
        rot13(text, out);
        binary(text, out);
        unicodeEscapes(text, out);

        if (out.size() == 1) {
            out.add(new Result("No match",
                    "Not Base64, hex, URL-encoded, HTML entities, ROT13, binary or a JWT.",
                    Result.WARN));
        }
        return out;
    }

    private static void jwt(String text, List<Result> out) {
        String[] p = text.split("\\.");
        if (p.length != 3) {
            return;
        }
        try {
            String header = b64url(p[0]);
            String payload = b64url(p[1]);
            if (header == null || payload == null) {
                return;
            }
            out.add(new Result("JWT header", pretty(header), Result.OK));
            out.add(new Result("JWT payload", pretty(payload), Result.OK));
            out.add(new Result("JWT signature",
                    p[2].isEmpty() ? "(none — unsigned token)" : p[2], Result.WARN));
            out.add(new Result("Careful",
                    "Decoding is not verification. Anyone can write any claims into a JWT.",
                    Result.WARN));
        } catch (Exception ignored) {
            // not a JWT
        }
    }

    private static void base64(String text, List<Result> out) {
        if (text.length() < 8) {
            return;
        }
        String decoded = b64(text);
        if (decoded != null) {
            out.add(new Result("Base64 → text", clip(decoded), Result.OK));
        }
        String urlDecoded = b64url(text);
        if (urlDecoded != null && (decoded == null || !urlDecoded.equals(decoded))) {
            out.add(new Result("Base64 (URL-safe) → text", clip(urlDecoded), Result.OK));
        }
    }

    private static void hex(String text, List<Result> out) {
        String clean = text.replaceAll("[\\s:,-]", "").replaceFirst("^0[xX]", "");
        if (clean.length() < 4 || clean.length() % 2 != 0 || !clean.matches("^[0-9a-fA-F]+$")) {
            return;
        }
        byte[] bytes = new byte[clean.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(clean.substring(i * 2, i * 2 + 2), 16);
        }
        String s = new String(bytes);
        if (printable(s)) {
            out.add(new Result("Hex → text", clip(s), Result.OK));
        } else {
            out.add(new Result("Hex → bytes",
                    bytes.length + " bytes, not text (binary data)", Result.INFO));
        }
    }

    private static void url(String text, List<Result> out) {
        if (text.indexOf('%') < 0 && text.indexOf('+') < 0) {
            return;
        }
        try {
            String d = URLDecoder.decode(text, "UTF-8");
            if (!d.equals(text)) {
                out.add(new Result("URL encoded → text", clip(d), Result.OK));
            }
        } catch (Exception ignored) {
            // not URL encoded
        }
    }

    private static void html(String text, List<Result> out) {
        if (text.indexOf('&') < 0) {
            return;
        }
        String d = text
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&nbsp;", " ").replace("&amp;", "&");
        d = decodeNumeric(d, true);
        d = decodeNumeric(d, false);
        if (!d.equals(text)) {
            out.add(new Result("HTML entities → text", clip(d), Result.OK));
        }
    }

    private static String decodeNumeric(String s, boolean hex) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile(hex ? "&#x([0-9a-fA-F]+);" : "&#([0-9]+);")
                .matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            try {
                int cp = Integer.parseInt(m.group(1), hex ? 16 : 10);
                m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(
                        new String(Character.toChars(cp))));
            } catch (Exception e) {
                m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(m.group()));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static void rot13(String text, List<Result> out) {
        StringBuilder sb = new StringBuilder();
        boolean letters = false;
        for (char c : text.toCharArray()) {
            if (c >= 'a' && c <= 'z') {
                sb.append((char) ('a' + (c - 'a' + 13) % 26));
                letters = true;
            } else if (c >= 'A' && c <= 'Z') {
                sb.append((char) ('A' + (c - 'A' + 13) % 26));
                letters = true;
            } else {
                sb.append(c);
            }
        }
        if (letters) {
            out.add(new Result("ROT13", clip(sb.toString()), Result.INFO));
        }
    }

    private static void binary(String text, List<Result> out) {
        String clean = text.replaceAll("\\s", "");
        if (clean.length() < 8 || !clean.matches("^[01]+$") || clean.length() % 8 != 0) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < clean.length(); i += 8) {
            sb.append((char) Integer.parseInt(clean.substring(i, i + 8), 2));
        }
        if (printable(sb.toString())) {
            out.add(new Result("Binary → text", clip(sb.toString()), Result.OK));
        }
    }

    private static void unicodeEscapes(String text, List<Result> out) {
        if (!text.contains("\\u")) {
            return;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\\\u([0-9a-fA-F]{4})").matcher(text);
        StringBuffer sb = new StringBuffer();
        boolean any = false;
        while (m.find()) {
            any = true;
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(
                    String.valueOf((char) Integer.parseInt(m.group(1), 16))));
        }
        m.appendTail(sb);
        if (any) {
            out.add(new Result("\\u escapes → text", clip(sb.toString()), Result.OK));
        }
    }

    private static String b64(String text) {
        try {
            byte[] raw = Base64.decode(text, Base64.DEFAULT);
            String s = new String(raw, "UTF-8");
            return printable(s) ? s : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String b64url(String text) {
        try {
            byte[] raw = Base64.decode(text, Base64.URL_SAFE | Base64.NO_WRAP);
            String s = new String(raw, "UTF-8");
            return printable(s) ? s : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean printable(String s) {
        if (s == null || s.isEmpty()) {
            return false;
        }
        int ok = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 32 || c == '\n' || c == '\t' || c == '\r') {
                ok++;
            }
        }
        return ok * 100 / s.length() >= 90;
    }

    private static String pretty(String json) {
        try {
            String t = json.trim();
            if (t.startsWith("{")) {
                return new JSONObject(t).toString(2);
            }
            if (t.startsWith("[")) {
                return new JSONArray(t).toString(2);
            }
        } catch (Exception ignored) {
            // not JSON, return as-is
        }
        return json;
    }

    private static String clip(String s) {
        String t = s.trim();
        return t.length() > MAX_SHOW ? t.substring(0, MAX_SHOW) + "…" : t;
    }
}
