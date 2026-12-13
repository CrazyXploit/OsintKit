package in.kunal.osintkit.modules;

import android.content.Context;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** Geolocation, ASN and network owner for an IP address or a hostname. */
public final class IpIntel {

    private IpIntel() {
    }

    private static boolean isIp(String q) {
        return q.matches("^\\d{1,3}(\\.\\d{1,3}){3}$") || (q.contains(":") && q.matches("^[0-9a-fA-F:]+$"));
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String q = input.trim();
        if (q.isEmpty()) {
            throw new IllegalArgumentException("Enter an IP address or a domain.");
        }

        List<Result> out = new ArrayList<>();
        String ip = q;

        if (!isIp(q)) {
            String host = DomainRecon.clean(q);
            String a = Net.dohFirst(host, "A");
            if (a == null) {
                throw new IllegalArgumentException("Could not resolve " + host + " to an IPv4 address.");
            }
            ip = a;
            out.add(new Result("Resolved", host + "  →  " + a, Result.OK));
        }

        JSONObject o = Net.get("https://ipwho.is/" + Net.enc(ip)).json();
        if (!o.optBoolean("success", true)) {
            throw new Exception(o.optString("message", "Lookup failed."));
        }

        out.add(new Result("IP", o.optString("ip", ip), Result.OK));
        out.add(new Result("Type", o.optString("type", "?"), Result.INFO));
        out.add(new Result("Country",
                o.optString("country") + " (" + o.optString("country_code") + ")", Result.INFO));
        out.add(new Result("Region / City",
                o.optString("region") + " / " + o.optString("city"), Result.INFO));
        out.add(new Result("Postal code", o.optString("postal", "-"), Result.INFO));
        out.add(new Result("Coordinates",
                o.optString("latitude") + ", " + o.optString("longitude"), Result.INFO));

        JSONObject conn = o.optJSONObject("connection");
        if (conn != null) {
            out.add(new Result("ISP", conn.optString("isp", "-"), Result.INFO));
            out.add(new Result("Organisation", conn.optString("org", "-"), Result.INFO));
            out.add(new Result("ASN",
                    conn.optString("asn") + "  " + conn.optString("domain"), Result.INFO));
        }

        JSONObject tz = o.optJSONObject("timezone");
        if (tz != null) {
            out.add(new Result("Timezone",
                    tz.optString("id") + "  (UTC" + tz.optString("utc") + ")", Result.INFO));
        }

        out.add(new Result("Reverse DNS", revDns(ip), Result.INFO));
        return out;
    }

    private static String revDns(String ip) {
        try {
            String[] p = ip.split("\\.");
            if (p.length != 4) {
                return "not available";
            }
            String name = p[3] + "." + p[2] + "." + p[1] + "." + p[0] + ".in-addr.arpa";
            String ptr = Net.dohFirst(name, "PTR");
            return ptr == null ? "none" : ptr;
        } catch (Exception e) {
            return "none";
        }
    }
}
