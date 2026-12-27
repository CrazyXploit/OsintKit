package in.kunal.osintkit.modules;

import android.util.Base64;

import java.io.InputStream;
import java.net.Authenticator;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.PasswordAuthentication;
import java.net.Proxy;
import java.net.URL;
import java.util.Locale;

/**
 * Checks a proxy by fetching a tiny page through it. Tries HTTP first, then SOCKS,
 * and reports protocol, latency and the exit IP the page saw.
 */
public final class ProxyChecker {

    public static final int TIMEOUT_MS = 6000;
    private static final String TEST_URL = "http://api.ipify.org";

    private ProxyChecker() {
    }

    public static final class Entry {
        public final String raw;
        public final String host;
        public final int port;
        public final String user;
        public final String pass;
        public final String scheme;

        Entry(String raw, String host, int port, String user, String pass, String scheme) {
            this.raw = raw;
            this.host = host;
            this.port = port;
            this.user = user;
            this.pass = pass;
            this.scheme = scheme;
        }

        public String key() {
            return host + ":" + port;
        }
    }

    public static final class Check {
        public boolean ok;
        public String type = "";
        public long ms;
        public String exitIp = "";
        public String error = "";
    }

    /** Accepts ip:port, ip:port:user:pass, user:pass@ip:port, with or without a scheme. */
    public static Entry parse(String line) {
        if (line == null) {
            return null;
        }
        String raw = line.trim();
        if (raw.isEmpty() || raw.startsWith("#")) {
            return null;
        }

        String s = raw;
        String scheme = "";
        int sep = s.indexOf("://");
        if (sep > 0) {
            scheme = s.substring(0, sep).toLowerCase(Locale.US);
            s = s.substring(sep + 3);
        }
        int slash = s.indexOf('/');
        if (slash >= 0) {
            s = s.substring(0, slash);
        }

        String user = null;
        String pass = null;
        int at = s.lastIndexOf('@');
        if (at > 0) {
            String creds = s.substring(0, at);
            s = s.substring(at + 1);
            String[] cp = creds.split(":", 2);
            user = cp[0];
            pass = cp.length > 1 ? cp[1] : "";
        }

        String[] parts = s.split(":");
        String host;
        int port;
        if (parts.length == 2) {
            host = parts[0];
            port = toPort(parts[1]);
        } else if (parts.length == 4) {
            host = parts[0];
            port = toPort(parts[1]);
            user = parts[2];
            pass = parts[3];
        } else {
            return null;
        }

        if (host.isEmpty() || port <= 0 || port > 65535) {
            return null;
        }
        return new Entry(raw, host, port, user, pass, scheme);
    }

    private static int toPort(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return -1;
        }
    }

    public static Check check(Entry e) {
        if (e.scheme.startsWith("socks")) {
            return socks(e);
        }
        Check http = attempt(e, Proxy.Type.HTTP, "HTTP");
        if (http.ok || !e.scheme.isEmpty()) {
            return http;
        }
        Check socks = socks(e);
        return socks.ok ? socks : http;
    }

    private static Check socks(Entry e) {
        synchronized (ProxyChecker.class) {
            try {
                if (e.user != null) {
                    Authenticator.setDefault(new Authenticator() {
                        @Override
                        protected PasswordAuthentication getPasswordAuthentication() {
                            return new PasswordAuthentication(e.user, e.pass.toCharArray());
                        }
                    });
                }
                return attempt(e, Proxy.Type.SOCKS, "SOCKS");
            } finally {
                if (e.user != null) {
                    Authenticator.setDefault(null);
                }
            }
        }
    }

    private static Check attempt(Entry e, Proxy.Type type, String label) {
        Check r = new Check();
        r.type = label;
        long t0 = System.currentTimeMillis();
        HttpURLConnection c = null;
        try {
            Proxy proxy = new Proxy(type, new InetSocketAddress(e.host, e.port));
            c = (HttpURLConnection) new URL(TEST_URL).openConnection(proxy);
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) OsintKit");
            c.setRequestProperty("Accept", "*/*");
            if (type == Proxy.Type.HTTP && e.user != null) {
                String creds = e.user + ":" + e.pass;
                c.setRequestProperty("Proxy-Authorization",
                        "Basic " + Base64.encodeToString(creds.getBytes("UTF-8"), Base64.NO_WRAP));
            }

            int code = c.getResponseCode();
            String body = "";
            if (code == 200) {
                try (InputStream in = c.getInputStream()) {
                    body = read(in);
                }
            }
            r.ms = System.currentTimeMillis() - t0;
            String ip = body.trim();
            if (code == 200 && ip.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
                r.ok = true;
                r.exitIp = ip;
            } else {
                r.error = "HTTP " + code;
            }
        } catch (java.net.SocketTimeoutException te) {
            r.ms = System.currentTimeMillis() - t0;
            r.error = "timeout";
        } catch (java.net.UnknownHostException he) {
            r.ms = System.currentTimeMillis() - t0;
            r.error = "bad host";
        } catch (Exception ex) {
            r.ms = System.currentTimeMillis() - t0;
            String msg = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase(Locale.US);
            if (msg.contains("refused")) {
                r.error = "refused";
            } else if (msg.contains("reset")) {
                r.error = "connection reset";
            } else {
                r.error = ex.getClass().getSimpleName();
            }
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
        return r;
    }

    private static String read(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        byte[] buf = new byte[512];
        int n;
        while ((n = in.read(buf)) > 0 && sb.length() < 200) {
            sb.append(new String(buf, 0, n, "UTF-8"));
        }
        return sb.toString();
    }
}
