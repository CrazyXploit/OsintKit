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
 * Checks one username across public sites.
 *
 * <p>Not every site can be read from HTTP alone, so each one carries a mode:
 * <ul>
 *   <li>{@code s} — plain status code: 200 exists, 404 does not.</li>
 *   <li>{@code a} — 200 is returned even when missing, so the body must NOT contain a marker.</li>
 *   <li>{@code p} — the body must CONTAIN a marker to count as found.</li>
 *   <li>{@code j} — JavaScript-only site: no request is made and no claim is made.</li>
 * </ul>
 */
public final class UsernameScan {

    private static final String[][] SITES = {
            // name, url template, mode, marker
            {"GitHub", "https://github.com/%s", "s", ""},
            {"GitLab", "https://gitlab.com/%s", "s", ""},
            {"Codeberg", "https://codeberg.org/%s", "s", ""},
            {"Bitbucket", "https://bitbucket.org/%s/", "s", ""},
            {"Reddit", "https://www.reddit.com/user/%s", "s", ""},
            {"Keybase", "https://keybase.io/%s", "s", ""},
            {"Flickr", "https://www.flickr.com/people/%s", "s", ""},
            {"Dribbble", "https://dribbble.com/%s", "s", ""},
            {"SoundCloud", "https://soundcloud.com/%s", "s", ""},
            {"Docker Hub", "https://hub.docker.com/u/%s", "s", ""},
            {"npm", "https://www.npmjs.com/~%s", "s", ""},
            {"PyPI", "https://pypi.org/user/%s/", "s", ""},
            {"YouTube", "https://www.youtube.com/@%s", "s", ""},
            {"Hacker News", "https://news.ycombinator.com/user?id=%s", "a", "No such user."},
            {"Steam", "https://steamcommunity.com/id/%s", "a", "could not be found"},
            {"Twitch", "https://www.twitch.tv/%s", "a", "time machine"},
            {"Telegram", "https://t.me/%s", "p", "tgme_page_title"},
            {"X", "https://x.com/%s", "j", ""},
            {"Instagram", "https://www.instagram.com/%s/", "j", ""},
            {"Threads", "https://www.threads.net/@%s", "j", ""},
            {"TikTok", "https://www.tiktok.com/@%s", "j", ""},
            {"Pinterest", "https://www.pinterest.com/%s/", "j", ""},
            {"Medium", "https://medium.com/@%s", "j", ""},
            {"Behance", "https://www.behance.net/%s", "j", ""},
            {"Kaggle", "https://www.kaggle.com/%s", "j", ""},
            {"Replit", "https://replit.com/@%s", "j", ""},
            {"HackerOne", "https://hackerone.com/%s", "j", ""},
            {"TryHackMe", "https://tryhackme.com/p/%s", "j", ""},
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

        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<Result>> futures = new ArrayList<>();
        for (final String[] site : SITES) {
            futures.add(pool.submit(() -> check(site, user)));
        }

        List<Result> found = new ArrayList<>();
        List<Result> manual = new ArrayList<>();
        List<Result> blocked = new ArrayList<>();
        int missing = 0;

        for (int i = 0; i < futures.size(); i++) {
            Result r;
            try {
                r = futures.get(i).get(25, TimeUnit.SECONDS);
            } catch (Exception e) {
                r = new Result(SITES[i][0], "timed out", Result.WARN);
            }
            if (r == null) {
                continue;
            }
            if (r.kind == Result.OK) {
                found.add(r);
            } else if ("j".equals(SITES[i][2])) {
                manual.add(r);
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

        if (!manual.isEmpty()) {
            out.add(new Result("Check by hand", manual.size()
                    + " JS-only sites — the page renders in a browser, not in HTTP", Result.INFO));
            out.addAll(manual);
        }
        if (!blocked.isEmpty()) {
            out.add(new Result("Inconclusive", blocked.size()
                    + " blocked or rate-limited the request", Result.WARN));
            out.addAll(blocked);
        }
        out.add(new Result("Not found", String.valueOf(missing), Result.INFO));
        return out;
    }

    private static Result check(String[] site, String user) {
        String name = site[0];
        String mode = site[2];
        String marker = site[3];
        String url = String.format(site[1], user);

        if ("j".equals(mode)) {
            return new Result(name, "JS-only page — open to check by hand", Result.WARN, url);
        }

        try {
            Net.Res r = Net.fetch(url, "GET", 12000);
            int code = r.code;

            if ("a".equals(mode)) {
                if (code == 404 || code == 410) {
                    return new Result(name, "not found", Result.BAD);
                }
                if (code >= 400) {
                    return new Result(name, "inconclusive (HTTP " + code + ")", Result.WARN, url);
                }
                boolean saysMissing = r.body.toLowerCase(Locale.US)
                        .contains(marker.toLowerCase(Locale.US));
                return saysMissing
                        ? new Result(name, "not found", Result.BAD)
                        : new Result(name, url, Result.OK, url);
            }

            if ("p".equals(mode)) {
                if (code >= 400) {
                    return new Result(name, "not found", Result.BAD);
                }
                boolean saysPresent = r.body.toLowerCase(Locale.US)
                        .contains(marker.toLowerCase(Locale.US));
                return saysPresent
                        ? new Result(name, url, Result.OK, url)
                        : new Result(name, "not found", Result.BAD);
            }

            if (code == 200) {
                return new Result(name, url, Result.OK, url);
            }
            if (code == 301 || code == 302 || code == 307 || code == 308) {
                return new Result(name, "exists (redirect)", Result.OK, url);
            }
            if (code == 404 || code == 410) {
                return new Result(name, "not found", Result.BAD);
            }
            return new Result(name, "inconclusive (HTTP " + code + ")", Result.WARN, url);
        } catch (Exception e) {
            return new Result(name, "unreachable: " + e.getMessage(), Result.WARN);
        }
    }
}
