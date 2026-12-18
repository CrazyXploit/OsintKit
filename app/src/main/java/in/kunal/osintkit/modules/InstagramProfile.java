package in.kunal.osintkit.modules;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import in.kunal.osintkit.JsonFlat;
import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/**
 * Public Instagram data with a choice of operation.
 *
 * <p>Profile, posts, highlights and reposts go to a public JSON endpoint that needs
 * no login and no token — the same one a logged-out browser calls. Single post uses
 * a second endpoint that resolves a shortcode.
 *
 * <p>Only what a visitor can already see: no follower graphs, no active stories, no
 * private accounts.
 */
public final class InstagramProfile {

    private static final String LURKE =
            "https://instagram-analytics-tjie.onrender.com/api/tools/instagram/";
    private static final String IGJOD = "https://ig-k1jod.vercel.app";

    /** Operation indexes, matching the labels in ToolRegistry. */
    public static final int OP_PROFILE = 0;
    public static final int OP_POSTS = 1;
    public static final int OP_HIGHLIGHTS = 2;
    public static final int OP_REPOSTS = 3;
    public static final int OP_POST = 4;

    private static final int MAX_ITEMS = 12;

    private InstagramProfile() {
    }

    public static List<Result> run(Context ctx, int operation, String input) throws Exception {
        String q = input == null ? "" : input.trim();
        if (q.isEmpty()) {
            throw new IllegalArgumentException(operation == OP_POST
                    ? "Enter a post link or shortcode."
                    : "Enter an Instagram username.");
        }

        switch (operation) {
            case OP_POSTS:
                return posts(q);
            case OP_HIGHLIGHTS:
                return highlights(q);
            case OP_REPOSTS:
                return reposts(q);
            case OP_POST:
                return singlePost(q);
            case OP_PROFILE:
            default:
                return profile(q);
        }
    }

    // ------------------------------------------------------------- operations ---

    private static List<Result> profile(String username) throws Exception {
        return profileRows(fetchProfile(username));
    }

    // --------------------------------------------------------- visual screen ---

    /** Public fetchers used by the profile screen. Each one logs its own HTTP. */
    public static JSONObject fetchProfile(String username) throws Exception {
        JSONObject body = new JSONObject();
        body.put("username", handle(username));
        body.put("allowPrivate", true);
        return post("profile", body);
    }

    public static JSONArray fetchPosts(String username) throws Exception {
        JSONObject body = new JSONObject();
        body.put("username", handle(username));
        JSONObject d = post("posts", body);
        JSONArray items = d.optJSONArray("items");
        return items == null ? new JSONArray() : items;
    }

    public static JSONArray fetchHighlights(String username) throws Exception {
        JSONObject body = new JSONObject();
        body.put("username", handle(username));
        JSONObject d = post("highlights", body);
        JSONArray items = d.optJSONArray("highlights");
        return items == null ? new JSONArray() : items;
    }

    /** Profile fields as result rows. */
    public static List<Result> profileRows(JSONObject d) {
        List<Result> out = new ArrayList<>();
        out.add(new Result("Username", "@" + pick(d, "username"), Result.OK,
                "https://www.instagram.com/" + pick(d, "username") + "/"));
        out.add(new Result("Name", dash(pick(d, "fullName")), Result.INFO));

        long followers = num(d, "followers");
        long following = num(d, "following");
        long posts = num(d, "posts");
        out.add(new Result("Followers", fmt(followers), followers > 0 ? Result.OK : Result.INFO));
        out.add(new Result("Following", fmt(following), Result.INFO));
        out.add(new Result("Posts", fmt(posts), Result.INFO));

        String verified = flag(d, "verified");
        if (!verified.isEmpty()) {
            out.add(new Result("Verified", verified,
                    "yes".equals(verified) ? Result.OK : Result.INFO));
        }
        String priv = flag(d, "private");
        if (!priv.isEmpty()) {
            out.add(new Result("Private account", priv,
                    "yes".equals(priv) ? Result.WARN : Result.INFO));
        }

        String pic = pick(d, "profilePicture");
        if (!pic.isEmpty()) {
            out.add(new Result("Profile picture URL", pic, Result.INFO, pic));
        }
        return out;
    }

    private static List<Result> posts(String username) throws Exception {
        JSONObject body = new JSONObject();
        body.put("username", handle(username));

        JSONObject d = post("posts", body);
        List<Result> out = new ArrayList<>();
        out.add(new Result("Username", "@" + pick(d, "username"), Result.OK,
                "https://www.instagram.com/" + pick(d, "username") + "/"));

        JSONArray items = d.optJSONArray("items");
        if (items == null || items.length() == 0) {
            out.add(new Result("Posts", "none returned", Result.WARN));
            return out;
        }

        out.add(new Result("Posts returned", items.length() + "", Result.OK));
        int shown = 0;
        for (int i = 0; i < items.length() && shown < MAX_ITEMS; i++) {
            JSONObject p = items.optJSONObject(i);
            if (p == null) {
                continue;
            }
            String code = pick(p, "code");
            String link = pick(p, "permalink");
            String kind = pick(p, "kind");
            String extra = p.optBoolean("isReel", false) ? "reel" : kind;
            out.add(new Result("Post " + (i + 1),
                    code + (extra.isEmpty() ? "" : "  ·  " + extra), Result.INFO,
                    link.isEmpty() ? null : link));
            shown++;
        }
        if (d.optBoolean("moreAvailable", false)) {
            out.add(new Result("Note", "more posts exist than this endpoint returns at once",
                    Result.INFO));
        }
        return out;
    }

    private static List<Result> highlights(String username) throws Exception {
        JSONObject body = new JSONObject();
        body.put("username", handle(username));

        JSONObject d = post("highlights", body);
        List<Result> out = new ArrayList<>();
        out.add(new Result("Username", "@" + pick(d, "username"), Result.OK));

        JSONArray list = d.optJSONArray("highlights");
        if (list == null || list.length() == 0) {
            out.add(new Result("Highlights", "none", Result.INFO));
            return out;
        }

        out.add(new Result("Highlights", list.length() + "", Result.OK));
        int shown = 0;
        for (int i = 0; i < list.length() && shown < MAX_ITEMS; i++) {
            JSONObject h = list.optJSONObject(i);
            if (h == null) {
                continue;
            }
            out.add(new Result("Highlight " + (i + 1),
                    dash(pick(h, "title")) + "  ·  id " + pick(h, "id"), Result.INFO));
            String cover = pick(h, "coverUrl");
            if (!cover.isEmpty()) {
                out.add(new Result("cover", cover, Result.INFO, cover));
            }
            shown++;
        }
        return out;
    }

    private static List<Result> reposts(String username) throws Exception {
        JSONObject body = new JSONObject();
        body.put("username", handle(username));

        JSONObject d = post("reposts", body);
        List<Result> out = new ArrayList<>();
        out.add(new Result("Username", "@" + pick(d, "username"), Result.OK));

        JSONArray items = d.optJSONArray("items");
        if (items == null || items.length() == 0) {
            out.add(new Result("Reposts", "none", Result.INFO));
            return out;
        }

        out.add(new Result("Reposts returned", items.length() + "", Result.OK));
        int shown = 0;
        for (int i = 0; i < items.length() && shown < MAX_ITEMS; i++) {
            JSONObject p = items.optJSONObject(i);
            if (p == null) {
                continue;
            }
            String code = pick(p, "code");
            String link = pick(p, "permalink");
            String kind = pick(p, "kind");
            JSONObject creator = p.optJSONObject("creator");
            String by = creator == null ? "" : pick(creator, "username");
            out.add(new Result("Repost " + (i + 1),
                    code + (kind.isEmpty() ? "" : "  ·  " + kind)
                            + (by.isEmpty() ? "" : "  ·  by @" + by),
                    Result.INFO, link.isEmpty() ? null : link));
            shown++;
        }
        return out;
    }

    private static List<Result> singlePost(String input) throws Exception {
        String code = input.trim();
        if (code.contains("instagram.com/")) {
            code = code.replaceFirst("^.*instagram\\.com/(p|reel|reels|tv)/", "");
        }
        code = code.replaceAll("[/?#].*$", "").trim();
        if (code.isEmpty()) {
            throw new IllegalArgumentException("That does not contain a post shortcode.");
        }

        String url = IGJOD + "/search?post=" + Net.enc(code);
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

        JSONObject post = obj(root, "\uD83D\uDDBC\uFE0F post", "post");
        if (post != null) {
            String link = pick(post, "\uD83D\uDD17 link", "permalink");
            out.add(new Result("Shortcode", dash(pick(post, "\uD83D\uDD16 code", "code")), Result.OK,
                    link.isEmpty() ? null : link));
            out.add(new Result("Author", dash(pick(post, "\uD83C\uDFF7\uFE0F author", "author")),
                    Result.INFO));
            out.add(new Result("Caption", dash(pick(post, "\uD83D\uDCAC caption", "caption")),
                    Result.INFO));
        }

        String error = pick(root, "\u274C error", "error");
        if (!error.isEmpty()) {
            out.add(new Result("Error", error, Result.BAD));
        }
        out.addAll(JsonFlat.rows(root.toString()));
        return out;
    }

    // ------------------------------------------------------------------ http ---

    /** POSTs to the public endpoint and returns its {@code data} object. */
    private static JSONObject post(String operation, JSONObject body) throws Exception {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Accept", "application/json");
        headers.put("Origin", "https://lurke.app");
        headers.put("Referer", "https://lurke.app/");

        String url = LURKE + operation;
        Net.Res r = Net.fetch(url, "POST", headers, body.toString(), 30000);

        if (!r.ok()) {
            throw new Exception(operation + " failed (HTTP " + r.code + "). "
                    + "Open the Raw tab to see what came back.");
        }

        JSONObject root = r.json();
        JSONObject data = root.optJSONObject("data");
        if (data == null) {
            String error = root.optString("error", "");
            throw new Exception(error.isEmpty()
                    ? "No data in the response — open the Raw tab."
                    : error);
        }
        return data;
    }

    // ---------------------------------------------------------------- helpers ---

    private static String handle(String input) {
        String h = input.replace("@", "").trim();
        if (h.contains("instagram.com/")) {
            h = h.replaceFirst("^.*instagram\\.com/", "");
            h = h.replaceAll("[/?#].*$", "");
        }
        return h;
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

    private static String dash(String s) {
        return s == null || s.trim().isEmpty() || "null".equals(s) ? "-" : s.trim();
    }

    private static String fmt(long v) {
        return String.format(Locale.US, "%,d", v);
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
                return o.optLong(k, 0L);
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
}
