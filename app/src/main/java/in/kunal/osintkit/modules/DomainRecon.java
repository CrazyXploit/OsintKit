package in.kunal.osintkit.modules;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** WHOIS/RDAP + DNS + certificate-transparency subdomains for one domain. */
public final class DomainRecon {

    private static final String[] DNS_TYPES = {"A", "AAAA", "MX", "NS", "TXT", "CAA"};

    private DomainRecon() {
    }

    public static String clean(String raw) {
        String d = raw.trim().toLowerCase();
        d = d.replaceFirst("^[a-z]+://", "");
        int slash = d.indexOf('/');
        if (slash > 0) {
            d = d.substring(0, slash);
        }
        if (d.startsWith("www.")) {
            d = d.substring(4);
        }
        return d;
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        final String domain = clean(input);
        if (!domain.contains(".")) {
            throw new IllegalArgumentException("That does not look like a domain.");
        }

        List<Result> out = new ArrayList<>();

        try {
            JSONObject o = Net.get("https://rdap.org/domain/" + domain).json();
            out.add(new Result("Domain", o.optString("ldhName", domain), Result.OK));

            String registrar = findRegistrar(o);
            if (registrar != null) {
                out.add(new Result("Registrar", registrar, Result.INFO));
            }

            JSONArray status = o.optJSONArray("status");
            if (status != null && status.length() > 0) {
                out.add(new Result("RDAP status", joinArray(status, "\n"), Result.INFO));
            }

            JSONArray events = o.optJSONArray("events");
            if (events != null) {
                for (int i = 0; i < events.length(); i++) {
                    JSONObject e = events.getJSONObject(i);
                    String action = e.optString("eventAction", "");
                    String date = e.optString("eventDate", "");
                    if (!action.isEmpty()) {
                        out.add(new Result("Event · " + action, date, Result.INFO));
                    }
                }
            }

            JSONArray ns = o.optJSONArray("nameservers");
            if (ns != null && ns.length() > 0) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < ns.length(); i++) {
                    String n = ns.getJSONObject(i).optString("ldhName", "");
                    if (!n.isEmpty()) {
                        sb.append(n).append('\n');
                    }
                }
                out.add(new Result("Nameservers", sb.toString().trim(), Result.INFO));
            }
        } catch (Exception e) {
            out.add(new Result("RDAP / WHOIS", "unavailable for this TLD", Result.WARN));
        }

        for (String type : DNS_TYPES) {
            String answer = Net.dohAll(domain, type);
            out.add(new Result("DNS " + type, answer == null ? "none" : answer,
                    answer == null ? Result.INFO : Result.OK));
        }

        try {
            JSONArray arr = Net.get("https://crt.sh/?q=%25." + domain + "&output=json", 15000)
                    .jsonArray();
            TreeSet<String> hosts = new TreeSet<>();
            for (int i = 0; i < arr.length(); i++) {
                String nv = arr.getJSONObject(i).optString("name_value", "");
                for (String line : nv.split("\n")) {
                    String t = line.trim().toLowerCase();
                    if (!t.isEmpty() && !t.startsWith("*")) {
                        hosts.add(t);
                    }
                }
            }
            out.add(new Result("Certificate subdomains", hosts.size() + " unique hosts", Result.OK));
            int shown = 0;
            for (String h : hosts) {
                out.add(new Result("host", h, Result.INFO));
                if (++shown >= 40) {
                    out.add(new Result("…", (hosts.size() - shown) + " more not shown", Result.INFO));
                    break;
                }
            }
        } catch (Exception e) {
            out.add(new Result("Certificate subdomains", "crt.sh unavailable", Result.WARN));
        }

        return out;
    }

    private static String findRegistrar(JSONObject o) {
        JSONArray ents = o.optJSONArray("entities");
        if (ents == null) {
            return null;
        }
        for (int i = 0; i < ents.length(); i++) {
            JSONObject e = ents.optJSONObject(i);
            if (e == null) {
                continue;
            }
            JSONArray roles = e.optJSONArray("roles");
            boolean isRegistrar = false;
            if (roles != null) {
                for (int j = 0; j < roles.length(); j++) {
                    if ("registrar".equals(roles.optString(j))) {
                        isRegistrar = true;
                        break;
                    }
                }
            }
            if (!isRegistrar) {
                continue;
            }
            JSONArray vcard = e.optJSONArray("vcardArray");
            if (vcard == null) {
                continue;
            }
            JSONArray props = vcard.optJSONArray(1);
            if (props == null) {
                continue;
            }
            for (int j = 0; j < props.length(); j++) {
                JSONArray p = props.optJSONArray(j);
                if (p != null && "fn".equals(p.optString(0))) {
                    String name = p.optString(3, "").trim();
                    if (!name.isEmpty()) {
                        return name;
                    }
                }
            }
        }
        return null;
    }

    private static String joinArray(JSONArray a, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length(); i++) {
            if (sb.length() > 0) {
                sb.append(sep);
            }
            sb.append(a.optString(i));
        }
        return sb.toString();
    }
}
