package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** Status line and response headers for a URL, without loading the page body. */
public final class HttpHeaders {

    private HttpHeaders() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String url = input.trim();
        if (url.isEmpty()) {
            throw new IllegalArgumentException("Enter a URL.");
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }

        Net.Res r = Net.fetch(url, "GET", 9000);
        List<Result> out = new ArrayList<>();
        out.add(new Result("URL", url, Result.INFO, url));
        out.add(new Result("Status", String.valueOf(r.code),
                r.code < 400 ? Result.OK : Result.WARN));

        boolean hasHsts = false;
        boolean hasCsp = false;
        boolean hasXfo = false;

        for (Map.Entry<String, String> e : r.headers.entrySet()) {
            String k = e.getKey();
            String v = e.getValue();
            out.add(new Result(k, v, Result.INFO));
            String lower = k.toLowerCase();
            if ("strict-transport-security".equals(lower)) {
                hasHsts = true;
            } else if ("content-security-policy".equals(lower)) {
                hasCsp = true;
            } else if ("x-frame-options".equals(lower)
                    || "content-security-policy".equals(lower)) {
                hasXfo = true;
            }
        }

        out.add(new Result("HSTS", hasHsts ? "present" : "missing",
                hasHsts ? Result.OK : Result.WARN));
        out.add(new Result("Content-Security-Policy", hasCsp ? "present" : "missing",
                hasCsp ? Result.OK : Result.WARN));
        out.add(new Result("Clickjacking guard", hasXfo ? "present" : "missing",
                hasXfo ? Result.OK : Result.WARN));
        return out;
    }
}
