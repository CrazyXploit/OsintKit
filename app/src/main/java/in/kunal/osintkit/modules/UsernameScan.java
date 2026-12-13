package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** Checks one username across a fixed list of public sites. */
public final class UsernameScan {

    private static final String[][] SITES = {
            {"GitHub", "https://github.com/%s"},
            {"GitLab", "https://gitlab.com/%s"},
            {"Codeberg", "https://codeberg.org/%s"},
            {"Bitbucket", "https://bitbucket.org/%s/"},
            {"Reddit", "https://www.reddit.com/user/%s"},
            {"Hacker News", "https://news.ycombinator.com/user?id=%s"},
            {"Keybase", "https://keybase.io/%s"},
            {"Instagram", "https://www.instagram.com/%s/"},
            {"X", "https://x.com/%s"},
            {"Threads", "https://www.threads.net/@%s"},
            {"TikTok", "https://www.tiktok.com/@%s"},
            {"Pinterest", "https://www.pinterest.com/%s/"},
            {"Flickr", "https://www.flickr.com/people/%s"},
            {"Steam", "https://steamcommunity.com/id/%s"},
            {"Twitch", "https://www.twitch.tv/%s"},
            {"SoundCloud", "https://soundcloud.com/%s"},
            {"Medium", "https://medium.com/@%s"},
            {"Behance", "https://www.behance.net/%s"},
            {"Dribbble", "https://dribbble.com/%s"},
            {"Kaggle", "https://www.kaggle.com/%s"},
            {"Docker Hub", "https://hub.docker.com/u/%s"},
            {"npm", "https://www.npmjs.com/~%s"},
            {"PyPI", "https://pypi.org/user/%s/"},
            {"Replit", "https://replit.com/@%s"},
            {"HackerOne", "https://hackerone.com/%s"},
            {"TryHackMe", "https://tryhackme.com/p/%s"},
            {"Telegram", "https://t.me/%s"},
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
            throw new IllegalArgumentException("Usernames are letters, digits, dot, dash, underscore only.");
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
            out.add(new Result("Inconclusive", String.valueOf(blocked.size()), Result.WARN));
            out.addAll(blocked);
        }
        out.add(new Result("Not found", String.valueOf(missing), Result.INFO));
        return out;
    }

    private static Result check(String site, String url) {
        try {
            Net.Res r = Net.fetch(url, "HEAD", 8000);
            if (r.code == 405 || r.code == 403 || r.code == 400 || r.code == 501) {
                r = Net.fetch(url, "GET", 8000);
            }
            int c = r.code;
            if (c == 200) {
                return new Result(site, url, Result.OK, url);
            }
            if (c == 301 || c == 302 || c == 307) {
                return new Result(site, "exists (redirect)", Result.OK, url);
            }
            if (c == 404 || c == 410) {
                return new Result(site, "not found", Result.BAD);
            }
            return new Result(site, "inconclusive (HTTP " + c + ")", Result.WARN, url);
        } catch (Exception e) {
            return new Result(site, "unreachable", Result.WARN);
        }
    }
}
