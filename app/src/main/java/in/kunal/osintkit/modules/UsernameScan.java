package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/**
 * Checks one username across the sites that answer HTTP honestly: 200 means the
 * profile exists, 404 means it does not.
 *
 * <p>Instagram, X, TikTok, Threads, Pinterest, Medium, Behance, Kaggle, Replit,
 * HackerOne, TryHackMe, Telegram, Steam, Twitch and Hacker News were removed on
 * purpose. They render in a browser and answer 200 for every handle, so any row
 * they produced was a guess dressed up as a result.
 */
public final class UsernameScan {

    private static final String[][] SITES = {
            {"GitHub", "https://github.com/%s"},
            {"GitLab", "https://gitlab.com/%s"},
            {"Codeberg", "https://codeberg.org/%s"},
            {"Bitbucket", "https://bitbucket.org/%s/"},
            {"Reddit", "https://www.reddit.com/user/%s"},
            {"Keybase", "https://keybase.io/%s"},
            {"Flickr", "https://www.flickr.com/people/%s"},
            {"Dribbble", "https://dribbble.com/%s"},
            {"SoundCloud", "https://soundcloud.com/%s"},
            {"Docker Hub", "https://hub.docker.com/u/%s"},
            {"npm", "https://www.npmjs.com/~%s"},
            {"PyPI", "https://pypi.org/user/%s/"},
            {"YouTube", "https://www.youtube.com/@%s"},
    };

    private UsernameScan() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String user = input.trim().replace("@", "");
        if (user.isEmpty()) {
            throw new IllegalArgumentException("Enter a username first.");
        }
        if (!user.matches("^[A-Za-z0-9._-]{1,40}$")) {
            throw new IllegalArgumentException(
                    "Usernames use letters, digits, dot, dash or underscore only.");
        }

        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<Result>> futures = new ArrayList<>();
        for (final String[] site : SITES) {
            futures.add(pool.submit(() -> check(site[0], String.format(site[1], user))));
        }

        List<Result> found = new ArrayList<>();
        List<Result> blocked = new ArrayList<>();
        int missing = 0;

        for (int i = 0; i < futures.size(); i++) {
            Result r;
            try {
                r = futures.get(i).get(20, TimeUnit.SECONDS);
            } catch (Exception e) {
                r = new Result(SITES[i][0], "timed out", Result.WARN);
            }
            if (r == null) {
                continue;
            }
            if (r.kind == Result.OK) {
                found.add(r);
            } else if (r.kind == Result.WARN) {
                blocked.add(r);
            } else {
                missing++;
            }
        }
        pool.shutdownNow();

        List<Result> out = new ArrayList<>();
        out.add(new Result("Profiles found", found.size() + " of " + SITES.length,
                found.isEmpty() ? Result.INFO : Result.OK));
        out.addAll(found);

        if (!blocked.isEmpty()) {
            out.add(new Result("Inconclusive", blocked.size()
                    + " blocked or rate-limited the request", Result.WARN));
            out.addAll(blocked);
        }
        out.add(new Result("Not found", String.valueOf(missing), Result.INFO));
        return out;
    }

    private static Result check(String site, String url) {
        try {
            Net.Res r = Net.fetch(url, "GET", 10000);
            int code = r.code;
            if (code == 200) {
                return new Result(site, url, Result.OK, url);
            }
            if (code == 301 || code == 302 || code == 307 || code == 308) {
                return new Result(site, "exists (redirect)", Result.OK, url);
            }
            if (code == 404 || code == 410) {
                return new Result(site, "not found", Result.BAD);
            }
            return new Result(site, "inconclusive (HTTP " + code + ")", Result.WARN, url);
        } catch (Exception e) {
            return new Result(site, "unreachable: " + e.getMessage(), Result.WARN);
        }
    }
}
