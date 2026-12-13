package in.kunal.osintkit;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Small HTTP + DNS-over-HTTPS helper. No third-party networking library. */
public final class Net {

    public static final String UA =
            "Mozilla/5.0 (Linux; Android 13; OsintKit/1.0) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36";

    public static final int TIMEOUT = 9000;
    private static final int MAX_BODY = 600_000;

    private Net() {
    }

    public static class Res {
        public final int code;
        public final String body;
        public final String url;
        public final Map<String, String> headers;
        public final String note;

        Res(int code, String body, String url, Map<String, String> headers, String note) {
            this.code = code;
            this.body = body == null ? "" : body;
            this.url = url;
            this.headers = headers;
            this.note = note;
        }

        public boolean ok() {
            return code >= 200 && code < 300;
        }

        public String header(String name) {
            for (Map.Entry<String, String> e : headers.entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase(name)) {
                    return e.getValue();
                }
            }
            return null;
        }

        public JSONObject json() throws Exception {
            return new JSONObject(body);
        }

        public JSONArray jsonArray() throws Exception {
            return new JSONArray(body);
        }
    }

    public static Res get(String url) throws Exception {
        return fetch(url, "GET", TIMEOUT);
    }

    public static Res get(String url, int timeoutMs) throws Exception {
        return fetch(url, "GET", timeoutMs);
    }

    public static Res fetch(String url, String method, int timeoutMs) throws Exception {
        return fetch(url, method, null, null, timeoutMs);
    }

    /** Full control: method, headers and body, for the API composer. */
    public static Res fetch(String url, String method, Map<String, String> custom,
                            String body, int timeoutMs) throws Exception {
        String verb = method == null || method.trim().isEmpty() ? "GET" : method.trim().toUpperCase();
        String override = null;

        if ("CONNECT".equals(verb)) {
            throw new Exception("CONNECT is a proxy tunnel verb — it has no meaning from an app.");
        }

        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            override = applyMethod(c, verb);

            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept-Language", "en-IN,en;q=0.9");
            c.setRequestProperty("Accept", "application/json, text/html;q=0.9,*/*;q=0.8");

            if (custom != null) {
                for (Map.Entry<String, String> e : custom.entrySet()) {
                    String k = e.getKey();
                    if (k == null || k.trim().isEmpty()) {
                        continue;
                    }
                    c.setRequestProperty(k.trim(), e.getValue() == null ? "" : e.getValue());
                }
            }
            if (override != null) {
                c.setRequestProperty("X-HTTP-Method-Override", verb);
            }

            boolean hasBody = body != null && !body.isEmpty()
                    && !"GET".equals(verb) && !"HEAD".equals(verb);
            if (hasBody) {
                c.setDoOutput(true);
                if (c.getRequestProperty("Content-Type") == null) {
                    c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                }
                byte[] bytes = body.getBytes("UTF-8");
                c.setFixedLengthStreamingMode(bytes.length);
                OutputStream os = c.getOutputStream();
                os.write(bytes);
                os.flush();
                os.close();
            }

            int code = c.getResponseCode();

            Map<String, String> headers = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() == null || e.getValue() == null || e.getValue().isEmpty()) {
                    continue;
                }
                headers.put(e.getKey(), e.getValue().get(0));
            }

            String text = "";
            try {
                InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in != null) {
                    String enc = c.getContentEncoding();
                    if (enc != null && enc.toLowerCase().contains("gzip")) {
                        in = new GZIPInputStream(in);
                    }
                    text = read(in);
                }
            } catch (Exception ignored) {
                // Some HEAD responses have no stream at all.
            }
            c.disconnect();

            RawLog.request(verb + (override != null ? " (as POST)" : ""), url, code, text);
            return new Res(code, text, url, headers, override);
        } catch (Exception e) {
            RawLog.failure(verb, url, e);
            throw e;
        }
    }

    /**
     * HttpURLConnection only accepts a fixed set of verbs. PATCH is not one of
     * them, so try the field directly and fall back to POST + override header.
     */
    private static String applyMethod(HttpURLConnection c, String verb) throws Exception {
        try {
            c.setRequestMethod(verb);
            return null;
        } catch (java.net.ProtocolException e) {
            if (!"PATCH".equals(verb)) {
                throw new Exception(verb + " is not supported by Android's HTTP stack.");
            }
        }
        try {
            java.lang.reflect.Field f = HttpURLConnection.class.getDeclaredField("method");
            f.setAccessible(true);
            f.set(c, verb);
            return null;
        } catch (Exception ignored) {
            c.setRequestMethod("POST");
            return "override";
        }
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
            if (bos.size() > MAX_BODY) {
                break;
            }
        }
        in.close();
        return new String(bos.toByteArray(), "UTF-8");
    }

    public static String enc(String s) throws Exception {
        return URLEncoder.encode(s, "UTF-8");
    }

    /** Google DNS-over-HTTPS: returns the raw JSON answer for a name/type pair. */
    public static JSONObject doh(String name, String type) throws Exception {
        return get("https://dns.google/resolve?name=" + enc(name) + "&type=" + type).json();
    }

    /** First answer of a DNS query, or null. */
    public static String dohFirst(String name, String type) {
        try {
            JSONArray a = doh(name, type).optJSONArray("Answer");
            if (a != null && a.length() > 0) {
                return a.getJSONObject(0).optString("data", null);
            }
        } catch (Exception ignored) {
            // fall through
        }
        return null;
    }

    /** All answers of a DNS query, one per line, or null when there are none. */
    public static String dohAll(String name, String type) {
        try {
            JSONArray a = doh(name, type).optJSONArray("Answer");
            if (a == null || a.length() == 0) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < a.length(); i++) {
                String d = a.getJSONObject(i).optString("data", "").trim();
                if (d.isEmpty()) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(d);
            }
            return sb.length() == 0 ? null : sb.toString();
        } catch (Exception ignored) {
            return null;
        }
    }
}
