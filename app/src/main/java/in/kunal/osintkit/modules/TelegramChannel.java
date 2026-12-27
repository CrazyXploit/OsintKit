package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/**
 * Reads the public web preview of a Telegram channel (t.me/s/&lt;name&gt;) and lists
 * its recent posts. No login, no API key — just the page Telegram serves publicly.
 */
public final class TelegramChannel {

    private static final int MAX_POSTS = 20;
    private static final Pattern TITLE =
            Pattern.compile("<meta property=\"og:title\" content=\"([^\"]*)\"");
    private static final Pattern TIME =
            Pattern.compile("<time datetime=\"([^\"]+)\"");
    private static final Pattern TEXT =
            Pattern.compile("<div class=\"tgme_widget_message_text[^\"]*\"[^>]*>(.*?)</div>",
                    Pattern.DOTALL);

    private TelegramChannel() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String channel = input == null ? "" : input.trim();
        channel = channel.replaceAll("(?i)^.*t\\.me/(s/)?", "");
        channel = channel.replaceAll("[/?#].*$", "").replace("@", "").trim();
        if (channel.isEmpty()) {
            throw new IllegalArgumentException("Enter a channel username or a t.me link.");
        }
        if (!channel.matches("[A-Za-z0-9_]{4,40}")) {
            throw new IllegalArgumentException("That does not look like a channel username.");
        }

        String url = "https://t.me/s/" + channel;
        Net.Res r = Net.get(url, 20000);
        if (!r.ok()) {
            throw new Exception("Telegram returned HTTP " + r.code + " for " + url);
        }
        String html = r.body;

        List<Result> out = new ArrayList<>();
        out.add(new Result("Channel", "@" + channel, Result.OK, "https://t.me/" + channel));

        Matcher tm = TITLE.matcher(html);
        if (tm.find()) {
            out.add(new Result("Title", unescape(tm.group(1)), Result.INFO));
        }

        int index = 0;
        int count = 0;
        int cursor = 0;
        while (count < MAX_POSTS) {
            int start = html.indexOf("class=\"tgme_widget_message ", cursor);
            if (start < 0) {
                break;
            }
            int next = html.indexOf("class=\"tgme_widget_message ", start + 10);
            String chunk = html.substring(start, next < 0 ? html.length() : next);
            cursor = next < 0 ? html.length() : next;

            String date = "";
            Matcher dm = TIME.matcher(chunk);
            if (dm.find()) {
                date = dm.group(1).replace("T", " ").replace("+00:00", "").trim();
            }

            String text = "";
            Matcher xm = TEXT.matcher(chunk);
            if (xm.find()) {
                text = strip(xm.group(1));
            }
            if (text.isEmpty()) {
                continue;
            }
            count++;
            out.add(new Result("Post " + count + (date.isEmpty() ? "" : "  ·  " + date),
                    truncate(text, 260), Result.INFO));
        }

        if (count == 0) {
            out.add(new Result("Posts", "none found — the channel may be private, empty, or not a public channel",
                    Result.WARN));
        }
        return out;
    }

    private static String strip(String html) {
        String s = html.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("<[^>]+>", "");
        s = unescape(s);
        return s.replaceAll("[ \\t]+", " ").trim();
    }

    private static String unescape(String s) {
        return s.replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&nbsp;", " ");
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
