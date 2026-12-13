package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** Builds ready-to-tap search queries (dorks) for a name, handle, domain or email. */
public final class DorkBuilder {

    private DorkBuilder() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String q = input.trim();
        if (q.isEmpty()) {
            throw new IllegalArgumentException("Enter a name, handle, domain or email.");
        }
        String e = Net.enc(q);
        String quoted = Net.enc("\"" + q + "\"");

        List<Result> out = new ArrayList<>();
        out.add(new Result("Target", q, Result.OK));

        out.add(new Result("Google · everything",
                "google.com/search?q=" + quoted, Result.INFO,
                "https://www.google.com/search?q=" + quoted));
        out.add(new Result("Google · social profiles",
                "site:instagram.com OR site:x.com OR site:facebook.com",
                Result.INFO,
                "https://www.google.com/search?q=" + quoted
                        + "+%28site%3Ainstagram.com+OR+site%3Ax.com+OR+site%3Afacebook.com%29"));
        out.add(new Result("Google · documents",
                "filetype:pdf OR filetype:docx", Result.INFO,
                "https://www.google.com/search?q=" + quoted + "+%28filetype%3Apdf+OR+filetype%3Adocx%29"));
        out.add(new Result("Google · leaked config",
                "site:pastebin.com OR site:ghostbin.com", Result.INFO,
                "https://www.google.com/search?q=" + quoted + "+%28site%3Apastebin.com%29"));
        out.add(new Result("Google · indexed emails",
                "intext:@domain", Result.INFO,
                "https://www.google.com/search?q=" + e + "+%22%40%22+intext%3A%40gmail.com"));

        out.add(new Result("GitHub · code mentions",
                "github.com/search?type=code", Result.INFO,
                "https://github.com/search?q=" + e + "&type=code"));
        out.add(new Result("GitHub · users", "github.com/search?type=users", Result.INFO,
                "https://github.com/search?q=" + e + "&type=users"));
        out.add(new Result("GitHub · commits", "github.com/search?type=commits", Result.INFO,
                "https://github.com/search?q=" + e + "&type=commits"));

        out.add(new Result("Bing · everything", "bing.com/search", Result.INFO,
                "https://www.bing.com/search?q=" + quoted));
        out.add(new Result("DuckDuckGo · everything", "duckduckgo.com", Result.INFO,
                "https://duckduckgo.com/?q=" + quoted));
        out.add(new Result("Yandex · everything", "yandex.com/search", Result.INFO,
                "https://yandex.com/search/?text=" + quoted));

        out.add(new Result("Reddit · mentions", "reddit.com/search", Result.INFO,
                "https://www.reddit.com/search/?q=" + e));
        out.add(new Result("Archive.org · snapshots", "web.archive.org", Result.INFO,
                "https://web.archive.org/web/*/" + e));
        out.add(new Result("Wayback CDX · URLs", "web.archive.org/cdx", Result.INFO,
                "https://web.archive.org/cdx/search/cdx?url=" + e + "&output=txt&limit=50"));
        out.add(new Result("crt.sh · certificate hosts", "crt.sh", Result.INFO,
                "https://crt.sh/?q=%25." + e));
        out.add(new Result("Shodan · hosts", "shodan.io/search", Result.INFO,
                "https://www.shodan.io/search?query=" + e));
        out.add(new Result("urlscan.io · scans", "urlscan.io", Result.INFO,
                "https://urlscan.io/domains/?q=" + e));
        out.add(new Result("VirusTotal · domain/IP", "virustotal.com", Result.INFO,
                "https://www.virustotal.com/gui/search/" + e));

        out.add(new Result("Tip", "Open a row to run that query in your browser.", Result.WARN));
        return out;
    }
}
