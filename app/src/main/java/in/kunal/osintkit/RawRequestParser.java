package in.kunal.osintkit;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a raw HTTP request copied out of a proxy (Burp, Reqable, Via, Charles)
 * and splits it into method, URL, headers and body.
 *
 * <p>Handles CRLF, HTTP/1.1 and HTTP/2 pseudo-headers, folded header lines,
 * repeated headers (cookies get joined with "; ") and headers-only pastes.
 */
public final class RawRequestParser {

    private static final Pattern REQUEST_LINE =
            Pattern.compile("^([A-Z]{3,7})\\s+(\\S+)\\s+HTTP/\\d(?:\\.\\d)?$");

    private static final Pattern HEADER_LINE =
            Pattern.compile("^[A-Za-z0-9!#$%&'*+.^_`|~-]+\\s*:\\s*.*$");

    /** These are set by the connection itself and must not be copied. */
    private static final Set<String> SKIP = new HashSet<>(Arrays.asList(
            "host", "content-length", "connection", "accept-encoding",
            "transfer-encoding", "upgrade", "http2-settings", "keep-alive",
            "te", "trailer", "proxy-connection"));

    public static class Parsed {
        public String method = "GET";
        public String url;
        public String body = "";
        public final List<ApiRequest.Header> headers = new ArrayList<>();
        public boolean ok;
        public String message;
    }

    private RawRequestParser() {
    }

    /** Cheap test so a normal JSON body is never mistaken for a request block. */
    public static boolean looksRaw(String text) {
        if (text == null || text.trim().isEmpty()) {
            return false;
        }
        String t = text.replace("\r\n", "\n").replace('\r', '\n').trim();
        String[] lines = t.split("\n");
        if (REQUEST_LINE.matcher(lines[0].trim()).matches()) {
            return true;
        }
        int headerish = 0;
        boolean host = false;
        for (String line : lines) {
            if (line.trim().isEmpty()) {
                break;
            }
            if (!HEADER_LINE.matcher(line).matches()) {
                return false;
            }
            headerish++;
            if (line.toLowerCase(Locale.US).startsWith("host:")) {
                host = true;
            }
        }
        return host && headerish >= 2;
    }

    public static Parsed parse(String text) {
        Parsed p = new Parsed();
        if (text == null || text.trim().isEmpty()) {
            p.message = "Nothing was pasted.";
            return p;
        }

        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        int i = 0;
        while (i < lines.length && lines[i].trim().isEmpty()) {
            i++;
        }
        if (i >= lines.length) {
            p.message = "Nothing was pasted.";
            return p;
        }

        String target = null;
        Matcher m = REQUEST_LINE.matcher(lines[i].trim());
        if (m.matches()) {
            p.method = m.group(1).toUpperCase(Locale.US);
            target = m.group(2);
            i++;
        }

        Map<String, ApiRequest.Header> headers = new LinkedHashMap<>();
        StringBuilder body = new StringBuilder();
        boolean inBody = false;

        for (; i < lines.length; i++) {
            String line = lines[i];
            if (!inBody) {
                if (line.trim().isEmpty()) {
                    inBody = true;
                    continue;
                }
                if (line.startsWith(" ") || line.startsWith("\t")) {
                    continue;
                }
                int colon = line.indexOf(':');
                if (colon <= 0) {
                    continue;
                }
                String key = line.substring(0, colon).trim();
                String value = line.substring(colon + 1).trim();
                if (key.startsWith(":")) {
                    if (":authority".equalsIgnoreCase(key)) {
                        headers.put("host", new ApiRequest.Header("host", value));
                    }
                    continue;
                }
                String lower = key.toLowerCase(Locale.US);
                ApiRequest.Header existing = headers.get(lower);
                if (existing != null) {
                    String joiner = "cookie".equals(lower) ? "; " : ", ";
                    existing.value = existing.value + joiner + value;
                } else {
                    headers.put(lower, new ApiRequest.Header(key, value));
                }
            } else {
                if (body.length() > 0) {
                    body.append('\n');
                }
                body.append(line);
            }
        }

        String host = headers.containsKey("host") ? headers.get("host").value : null;

        String url = null;
        if (target != null && (target.startsWith("http://") || target.startsWith("https://"))) {
            url = target;
        } else if (host != null && !host.trim().isEmpty()) {
            String path = target == null ? "/" : target;
            if (!path.startsWith("/")) {
                path = "/" + path;
            }
            // Always https unless the request line carried an absolute URL: the app
            // blocks cleartext, and a captured "http://" origin header is usually
            // just the page that made the call.
            url = "https://" + host.trim() + path;
        }

        if (url == null) {
            p.message = "No host header and no absolute URL, so there is no target to call.";
            return p;
        }

        for (Map.Entry<String, ApiRequest.Header> e : headers.entrySet()) {
            if (!SKIP.contains(e.getKey())) {
                p.headers.add(e.getValue());
            }
        }

        p.url = url;
        p.body = body.toString().trim();
        p.ok = true;
        p.message = "ok";
        return p;
    }
}
