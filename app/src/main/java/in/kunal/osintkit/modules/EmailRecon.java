package in.kunal.osintkit.modules;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** Mail server, SPF/DMARC posture and known breach exposure for an email address. */
public final class EmailRecon {

    private static final String EMAIL_RE =
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    private EmailRecon() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String email = input.trim().toLowerCase();
        if (!email.matches(EMAIL_RE)) {
            throw new IllegalArgumentException("That is not a valid email address.");
        }
        String domain = email.substring(email.indexOf('@') + 1);

        List<Result> out = new ArrayList<>();
        out.add(new Result("Email", email, Result.OK));
        out.add(new Result("Domain", domain, Result.INFO));

        String mx = Net.dohAll(domain, "MX");
        out.add(new Result("MX records", mx == null ? "none — domain may not receive mail" : mx,
                mx == null ? Result.BAD : Result.OK));

        String spf = null;
        String txt = Net.dohAll(domain, "TXT");
        if (txt != null) {
            for (String line : txt.split("\n")) {
                if (line.toLowerCase().contains("v=spf1")) {
                    spf = line.replace("\"", "");
                    break;
                }
            }
        }
        out.add(new Result("SPF", spf == null ? "not published" : spf,
                spf == null ? Result.WARN : Result.OK));

        String dmarc = Net.dohAll("_dmarc." + domain, "TXT");
        out.add(new Result("DMARC", dmarc == null ? "not published" : dmarc.replace("\"", ""),
                dmarc == null ? Result.WARN : Result.OK));

        String dkim = Net.dohFirst("default._domainkey." + domain, "TXT");
        out.add(new Result("DKIM (default selector)",
                dkim == null ? "not found on the default selector" : "published",
                dkim == null ? Result.INFO : Result.OK));

        try {
            Net.Res r = Net.get("https://api.xposedornot.com/v1/check-email/" + Net.enc(email));
            if (r.code == 401 || r.code == 403) {
                out.add(new Result("Breach exposure",
                        "breach API refused the request (HTTP " + r.code + ")", Result.WARN));
            } else if (r.code == 429) {
                out.add(new Result("Breach exposure",
                        "rate-limited by the breach API — retry in a minute", Result.WARN));
            } else if (r.code == 404 || r.body.toLowerCase().contains("not found")) {
                out.add(new Result("Breach exposure", "no known breaches", Result.OK));
            } else {
                Set<String> names = parseBreaches(r.body);
                if (names.isEmpty()) {
                    out.add(new Result("Breach exposure", "no known breaches", Result.OK));
                } else {
                    out.add(new Result("Breach exposure",
                            "found in " + names.size() + " breach(es)", Result.BAD));
                    StringBuilder sb = new StringBuilder();
                    for (String n : names) {
                        sb.append(n).append('\n');
                    }
                    out.add(new Result("Breach names", sb.toString().trim(), Result.WARN));
                }
            }
        } catch (Exception e) {
            out.add(new Result("Breach exposure", "breach API unreachable", Result.WARN));
        }

        return out;
    }

    private static Set<String> parseBreaches(String body) {
        Set<String> names = new LinkedHashSet<>();
        try {
            JSONObject o = new JSONObject(body);
            for (String key : new String[]{"breaches", "breaches_details", "emailBreaches"}) {
                Object v = o.opt(key);
                JSONArray arr = null;
                if (v instanceof JSONArray) {
                    arr = (JSONArray) v;
                }
                if (arr == null) {
                    continue;
                }
                for (int i = 0; i < arr.length(); i++) {
                    Object item = arr.opt(i);
                    if (item instanceof JSONArray) {
                        JSONArray inner = (JSONArray) item;
                        for (int j = 0; j < inner.length(); j++) {
                            String s = inner.optString(j, "").trim();
                            if (!s.isEmpty()) {
                                names.add(s);
                            }
                        }
                    } else if (item instanceof JSONObject) {
                        String n = ((JSONObject) item).optString("name", "").trim();
                        if (!n.isEmpty()) {
                            names.add(n);
                        }
                    } else if (item != null) {
                        String s = String.valueOf(item).trim();
                        if (!s.isEmpty() && !"null".equals(s)) {
                            names.add(s);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // unparseable body: treated as no data
        }
        return names;
    }
}
