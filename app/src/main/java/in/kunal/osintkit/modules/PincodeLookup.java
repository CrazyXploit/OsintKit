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

/** Indian PIN code: postal region, district and the post offices under it. */
public final class PincodeLookup {

    private static final String[] REGIONS = {
            "1 — Delhi, Haryana, Punjab, Himachal, J&K, Ladakh",
            "2 — Uttar Pradesh, Uttarakhand",
            "3 — Rajasthan, Gujarat",
            "4 — Maharashtra, Madhya Pradesh, Chhattisgarh",
            "5 — Telangana, Andhra Pradesh, Karnataka",
            "6 — Tamil Nadu, Kerala",
            "7 — West Bengal, Odisha, Assam, North-East",
            "8 — Bihar, Jharkhand",
            "9 — Army Postal Service (APO/FPO)",
    };

    private PincodeLookup() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String pin = input.replaceAll("\\D", "");
        if (!pin.matches("^[1-9][0-9]{5}$")) {
            throw new IllegalArgumentException("A PIN code is 6 digits and cannot start with 0.");
        }

        List<Result> out = new ArrayList<>();
        out.add(new Result("PIN code", pin, Result.OK));
        out.add(new Result("Region", REGIONS[pin.charAt(0) - '1'], Result.INFO));
        out.add(new Result("Sorting district", pin.substring(0, 3), Result.INFO));

        Net.Res r = Net.get("https://api.postalpincode.in/pincode/" + pin);
        if (!r.ok()) {
            throw new Exception("Lookup failed (HTTP " + r.code + ")");
        }

        JSONArray arr = r.jsonArray();
        if (arr.length() == 0) {
            throw new Exception("No data returned for " + pin);
        }

        JSONObject first = arr.getJSONObject(0);
        String status = first.optString("Status", "");
        if (!"Success".equalsIgnoreCase(status)) {
            out.add(new Result("Result", first.optString("Message", "no records"), Result.WARN));
            return out;
        }

        Set<String> names = new LinkedHashSet<>();
        String state = null;
        String district = null;
        String division = null;
        String circle = null;

        JSONArray po = first.optJSONArray("PostOffice");
        if (po != null) {
            for (int i = 0; i < po.length(); i++) {
                JSONObject p = po.optJSONObject(i);
                if (p == null) {
                    continue;
                }
                String name = p.optString("Name", "").trim();
                String type = p.optString("BranchType", "").trim();
                if (!name.isEmpty()) {
                    names.add(type.isEmpty() ? name : name + "  (" + type + ")");
                }
                if (state == null) {
                    state = p.optString("State", "");
                    district = p.optString("District", "");
                    division = p.optString("Division", "");
                    circle = p.optString("Circle", "");
                }
            }
        }

        out.add(new Result("State", dash(state), Result.OK));
        out.add(new Result("District", dash(district), Result.INFO));
        out.add(new Result("Division", dash(division), Result.INFO));
        out.add(new Result("Postal circle", dash(circle), Result.INFO));
        out.add(new Result("Post offices", names.size() + " under this PIN", Result.OK));

        int shown = 0;
        for (String n : names) {
            out.add(new Result("office", n, Result.INFO));
            if (++shown >= 25) {
                out.add(new Result("…", (names.size() - shown) + " more not shown", Result.INFO));
                break;
            }
        }
        return out;
    }

    private static String dash(String s) {
        return s == null || s.trim().isEmpty() ? "-" : s.trim();
    }
}
