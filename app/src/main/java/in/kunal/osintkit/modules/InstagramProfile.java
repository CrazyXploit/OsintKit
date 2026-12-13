package in.kunal.osintkit.modules;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/**
 * Public Instagram profile data through an HTTPS lookup endpoint.
 *
 * <p>Only what a logged-out visitor can already see: handle, display name,
 * follower and post counts, verified flag, bio and avatar URL. No login, no
 * private accounts, no post scraping. Type a full https:// URL to point it
 * somewhere else.
 */
public final class InstagramProfile {

    private static final String BASE = "https://ig-k1jod.vercel.app";

    private InstagramProfile() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String q = input == null ? "" : input.trim();
        if (q.isEmpty()) {
            throw new IllegalArgumentException(
                    "Enter a username, post:<shortcode>, or a full https:// URL.");
        }

        String url;
        if (q.startsWith("http://") || q.startsWith("https://")) {
            url = q;
        } else if (q.toLowerCase(Locale.US).startsWith("post:")) {
            url = BASE + "/search?post=" + Net.enc(q.substring(5).trim());
        } else {
            url = BASE + "/search?ig=" + Net.enc(q.replace("@", "")) + "&n=0";
        }

        Net.Res r = Net.get(url, 30000);

        List<Result> out = new ArrayList<>();
        out.add(new Result("Endpoint", url, Result.INFO));
        out.add(new Result("HTTP", String.valueOf(r.code), r.ok() ? Result.OK : Result.BAD));

        JSONObject root;
        try {
            root = r.json();
        } catch (Exception e) {
            throw new Exception("The endpoint did not return JSON (HTTP " + r.code + "). "
                    + "Open the Raw tab to see what came back.");
        }

        boolean success = bool(root, "\u2705 success", "success");
        out.add(new Result("Lookup", success ? "successful" : "failed",
                success ? Result.OK : Result.BAD));

        String took = pick(root, "\u23F1\uFE0F time_taken", "time_taken");
        if (!took.isEmpty()) {
            out.add(new Result("Server time", took, Result.INFO));
        }

        JSONObject profile = obj(root, "\uD83D\uDC64 profile", "profile");
        if (profile != null) {
            addProfile(profile, out);
        }

        JSONArray posts = arr(root, "\uD83D\uDDBC\uFE0F recent_posts", "recent_posts");
        addPosts(posts, out);

        String error = pick(root, "\u274C error", "error");
        if (!error.isEmpty()) {
            out.add(new Result("Error", error, Result.BAD));
        }
        String hint = pick(root, "\uD83D\uDCA1 hint", "hint");
        if (!hint.isEmpty()) {
            out.add(new Result("Hint", hint, Result.WARN));
        }
        String note = pick(root, "\u2139\uFE0F note", "note");
        if (!note.isEmpty()) {
            out.add(new Result("Note", note, Result.INFO));
        }
        String source = pick(root, "\uD83C\uDF10 source", "source");
        if (!source.isEmpty()) {
            out.add(new Result("Source", source, Result.INFO));
        }

        return out;
    }

    private static void addProfile(JSONObject p, List<Result> out) {
        String handle = pick(p, "\uD83C\uDFF7\uFE0F username", "username");
        String link = pick(p, "\uD83C\uDF10 url", "url", "profile_url");
        if (handle.isEmpty()) {
            handle = link.replaceFirst("^https?://(www\\.)?instagram\\.com/", "");
        }
        if (!handle.isEmpty()) {
            out.add(new Result("Username", handle, Result.OK,
                    link.isEmpty() ? "https://www.instagram.com/" + handle.replace("@", "") : link));
        }

        String name = pick(p, "\uD83D\uDCDB name", "name", "full_name");
        if (!name.isEmpty()) {
            out.add(new Result("Name", name, Result.OK));
        }

        long followers = num(p, "\uD83D\uDC65 followers_exact", "followers_exact");
        String followersShort = pick(p, "\uD83D\uDC65 followers", "followers");
        if (followers > 0 || !followersShort.isEmpty()) {
            String value = followers > 0
                    ? String.format(Locale.US, "%,d", followers)
                    : followersShort;
            if (followers > 0 && !followersShort.isEmpty()) {
                value = followersShort + "   (" + String.format(Locale.US, "%,d", followers) + ")";
            }
            out.add(new Result("Followers", value, Result.OK));
        }

        long following = num(p, "\u27A1\uFE0F following", "following");
        if (following > 0) {
            out.add(new Result("Following", String.format(Locale.US, "%,d", following), Result.INFO));
        }

        long posts = num(p, "\uD83D\uDDBC\uFE0F posts_exact", "posts_exact");
        String postsShort = pick(p, "\uD83D\uDDBC\uFE0F posts", "posts");
        if (posts > 0 || !postsShort.isEmpty()) {
            out.add(new Result("Posts",
                    posts > 0 ? String.format(Locale.US, "%,d", posts) : postsShort, Result.INFO));
        }

        String verified = flag(p, "\u2611\uFE0F verified", "verified");
        if (!verified.isEmpty()) {
            out.add(new Result("Verified", verified,
                    "yes".equals(verified) ? Result.OK : Result.INFO));
        }

        String priv = flag(p, "\uD83D\uDD12 private", "is_private", "private");
        if (!priv.isEmpty()) {
            out.add(new Result("Private account", priv,
                    "yes".equals(priv) ? Result.WARN : Result.INFO));
        }

        String bio = pick(p, "\uD83D\uDCDD bio", "biography", "bio");
        if (!bio.isEmpty()) {
            out.add(new Result("Bio", bio, Result.INFO));
        }

        String summary = pick(p, "\uD83D\uDCCA summary", "summary", "og_description");
        if (!summary.isEmpty() && !summary.equals(bio)) {
            out.add(new Result("Page summary", summary, Result.INFO));
        }

        String category = pick(p, "\uD83D\uDCC2 category", "category_name");
        if (!category.isEmpty()) {
            out.add(new Result("Category", category, Result.INFO));
        }

        String city = pick(p, "\uD83D\uDCCD city", "city_name");
        if (!city.isEmpty()) {
            out.add(new Result("City", city, Result.INFO));
        }

        String ext = pick(p, "\uD83D\uDD17 link", "external_url");
        if (!ext.isEmpty()) {
            out.add(new Result("External link", ext, Result.INFO, ext));
        }

        String id = pick(p, "\uD83C\uDD94 id", "id", "pk");
        if (!id.isEmpty()) {
            out.add(new Result("Account id", id, Result.INFO));
        }

        String dp = pick(p, "\uD83D\uDCF8 dp", "profile_pic_url");
        if (!dp.isEmpty()) {
            out.add(new Result("Profile picture URL", dp, Result.INFO, dp));
        }
    }

    private static void addPosts(JSONArray posts, List<Result> out) {
        if (posts == null || posts.length() == 0) {
            out.add(new Result("Recent posts",
                    "none returned — the logged-out page carries no shortcodes. "
                            + "Use post:<code> for a single post.", Result.WARN));
            return;
        }
        out.add(new Result("Recent posts", posts.length() + " returned", Result.OK));
        for (int i = 0; i < Math.min(posts.length(), 6); i++) {
            JSONObject po = posts.optJSONObject(i);
            if (po == null) {
                continue;
            }
            String code = pick(po, "\uD83D\uDD16 code", "code", "shortcode");
            String permalink = pick(po, "\uD83D\uDD17 link", "permalink");
            String caption = pick(po, "\uD83D\uDCAC caption", "caption");
            String label = "Post " + (i + 1) + (code.isEmpty() ? "" : " · " + code);
            out.add(new Result(label,
                    caption.isEmpty() ? (permalink.isEmpty() ? "(no caption)" : permalink) : caption,
                    Result.INFO, permalink.isEmpty() ? null : permalink));
        }
    }

    private static String pick(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "").trim();
            if (!v.isEmpty() && !"null".equals(v)) {
                return v;
            }
        }
        return "";
    }

    private static boolean bool(JSONObject o, String... keys) {
        for (String k : keys) {
            if (o.has(k)) {
                return o.optBoolean(k, false);
            }
        }
        return false;
    }

    private static long num(JSONObject o, String... keys) {
        for (String k : keys) {
            if (o.has(k)) {
                long v = o.optLong(k, 0L);
                if (v != 0L) {
                    return v;
                }
            }
        }
        return 0L;
    }

    private static String flag(JSONObject o, String... keys) {
        for (String k : keys) {
            if (o.has(k)) {
                return o.optBoolean(k, false) ? "yes" : "no";
            }
        }
        return "";
    }

    private static JSONObject obj(JSONObject o, String... keys) {
        for (String k : keys) {
            JSONObject v = o.optJSONObject(k);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private static JSONArray arr(JSONObject o, String... keys) {
        for (String k : keys) {
            JSONArray v = o.optJSONArray(k);
            if (v != null) {
                return v;
            }
        }
        return null;
    }
}
