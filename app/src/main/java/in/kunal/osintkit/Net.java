package in.kunal.osintkit;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

        Res(int code, String body, String url, Map<String, String> headers) {
            this.code = code;
            this.body = body == null ? "" : body;
            this.url = url;
            this.headers = headers;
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
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "application/json, text/html;q=0.9,*/*;q=0.8");
            c.setRequestProperty("Accept-Language", "en-IN,en;q=0.9");

            int code = c.getResponseCode();

            Map<String, String> headers = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
                if (e.getKey() == null || e.getValue() == null || e.getValue().isEmpty()) {
                    continue;
                }
                headers.put(e.getKey(), e.getValue().get(0));
            }

            String body = "";
            try {
                InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                if (in != null) {
                    body = read(in);
                }
            } catch (Exception ignored) {
                // Some HEAD responses have no stream at all.
            }
            c.disconnect();

            RawLog.request(method, url, code, body);
            return new Res(code, body, url, headers);
        } catch (Exception e) {
            RawLog.failure(method, url, e);
            throw e;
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
