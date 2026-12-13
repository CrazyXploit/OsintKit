package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** Follows a shortened or redirected URL hop by hop without opening it. */
public final class RedirectTrace {

    private static final int MAX_HOPS = 10;

    private RedirectTrace() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String url = input.trim();
        if (url.isEmpty()) {
            throw new IllegalArgumentException("Paste a link first.");
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }

        List<Result> out = new ArrayList<>();
        String current = url;
        boolean looped = false;

        for (int hop = 1; hop <= MAX_HOPS; hop++) {
            Net.Res r = Net.fetch(current, "GET", 9000);
            out.add(new Result("Hop " + hop, r.code + "  " + current,
                    r.code >= 400 ? Result.WARN : Result.INFO, current));

            String location = r.header("Location");
            if (location == null) {
                out.add(new Result("Final destination", current, Result.OK, current));
                String server = r.header("Server");
                if (server != null) {
                    out.add(new Result("Server", server, Result.INFO));
                }
                return out;
            }

            String next = resolve(current, location);
            if (next.equals(current)) {
                looped = true;
                break;
            }
            current = next;
        }

        if (looped) {
            out.add(new Result("Note", "Redirect pointed back to the same URL.", Result.WARN));
        } else {
            out.add(new Result("Final destination", current, Result.OK, current));
            out.add(new Result("Note", "Stopped after " + MAX_HOPS + " hops.", Result.WARN));
        }
        return out;
    }

    private static String resolve(String base, String location) {
        try {
            if (location.startsWith("http://") || location.startsWith("https://")) {
                return location;
            }
            java.net.URI b = java.net.URI.create(base);
            return b.resolve(location).toString();
        } catch (Exception e) {
            return location;
        }
    }
}
