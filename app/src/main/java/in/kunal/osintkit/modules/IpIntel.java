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
        return q.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")
                || (q.contains(":") && q.matches("^[0-9a-fA-F:]+$"));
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

        JSONObject o = lookup(ip);

        out.add(new Result("IP", str(o, "ip"), Result.OK));
        out.add(new Result("Type", str(o, "type"), Result.INFO));
        out.add(new Result("Country", str(o, "country", "country_name")
                + " (" + str(o, "country_code") + ")", Result.INFO));
        out.add(new Result("Region / City",
                str(o, "region") + " / " + str(o, "city"), Result.INFO));
        out.add(new Result("Postal code", str(o, "postal"), Result.INFO));
        out.add(new Result("Coordinates",
                str(o, "latitude") + ", " + str(o, "longitude"), Result.INFO));

        JSONObject conn = o.optJSONObject("connection");
        String isp = conn != null ? conn.optString("isp", "") : str(o, "org");
        String org = conn != null ? conn.optString("org", "") : str(o, "org");
        String asn = conn != null ? conn.optString("asn", "") : str(o, "asn");

        out.add(new Result("ISP", blankToDash(isp), Result.INFO));
        out.add(new Result("Organisation", blankToDash(org), Result.INFO));
        out.add(new Result("ASN", blankToDash(asn), Result.INFO));

        JSONObject tz = o.optJSONObject("timezone");
        String tzId = tz != null ? tz.optString("id", "") : str(o, "timezone");
        out.add(new Result("Timezone", blankToDash(tzId), Result.INFO));
        out.add(new Result("Reverse DNS", revDns(ip), Result.INFO));
        return out;
    }

    /**
     * ipwho.is first, ipapi.co as a fallback — the free tiers rate-limit and a
     * single provider makes the tool look broken when it is only throttled.
     */
    private static JSONObject lookup(String ip) throws Exception {
        String firstError = null;
        try {
            Net.Res r = Net.get("https://ipwho.is/" + Net.enc(ip));
            if (r.ok()) {
                JSONObject o = r.json();
                if (o.optBoolean("success", true)) {
                    return o;
                }
                firstError = o.optString("message", "ipwho.is: no data");
            } else {
                firstError = "ipwho.is HTTP " + r.code;
            }
        } catch (Exception e) {
            firstError = "ipwho.is: " + e.getMessage();
        }

        Net.Res r2 = Net.get("https://ipapi.co/" + Net.enc(ip) + "/json/");
        if (!r2.ok()) {
            throw new Exception(firstError + " · ipapi.co HTTP " + r2.code);
        }
        JSONObject o2 = r2.json();
        if (o2.has("error")) {
            throw new Exception(firstError + " · ipapi.co: "
                    + o2.optString("reason", "lookup failed"));
        }
        return o2;
    }

    private static String str(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "").trim();
            if (!v.isEmpty() && !"null".equals(v)) {
                return v;
            }
        }
        return "-";
    }

    private static String blankToDash(String s) {
        return s == null || s.trim().isEmpty() || "null".equals(s) ? "-" : s.trim();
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
