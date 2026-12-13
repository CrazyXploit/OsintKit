package in.kunal.osintkit.modules;

import android.content.Context;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.Net;
import in.kunal.osintkit.Result;

/** Bank branch details for an Indian IFSC code. */
public final class IfscLookup {

    private IfscLookup() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String code = input.trim().toUpperCase().replaceAll("\\s", "");
        if (!code.matches("^[A-Z]{4}0[A-Z0-9]{6}$")) {
            throw new IllegalArgumentException(
                    "IFSC is 11 characters: 4 letters, a 0, then 6 more. Example: HDFC0001234");
        }

        List<Result> out = new ArrayList<>();
        out.add(new Result("IFSC", code, Result.OK));
        out.add(new Result("Bank code", code.substring(0, 4), Result.INFO));
        out.add(new Result("Branch code", code.substring(5), Result.INFO));

        Net.Res r = Net.get("https://ifsc.razorpay.com/" + code);
        if (r.code == 404) {
            throw new Exception("No branch found for " + code
                    + ". Check the code — the 5th character must be a zero.");
        }
        if (!r.ok()) {
            throw new Exception("Lookup failed (HTTP " + r.code + ")");
        }

        JSONObject o = r.json();
        add(out, "Bank", o.optString("BANK"));
        add(out, "Branch", o.optString("BRANCH"));
        add(out, "Address", o.optString("ADDRESS"));
        add(out, "City", o.optString("CITY"));
        add(out, "District", o.optString("DISTRICT"));
        add(out, "State", o.optString("STATE"));
        add(out, "Centre", o.optString("CENTRE"));
        add(out, "Contact", o.optString("CONTACT"));
        add(out, "MICR", o.optString("MICR"));
        add(out, "SWIFT", o.optString("SWIFT"));
        add(out, "ISO 3166", o.optString("ISO3166"));

        out.add(new Result("UPI", yesNo(o.optBoolean("UPI", false)), Result.INFO));
        out.add(new Result("NEFT", yesNo(o.optBoolean("NEFT", false)), Result.INFO));
        out.add(new Result("RTGS", yesNo(o.optBoolean("RTGS", false)), Result.INFO));
        out.add(new Result("IMPS", yesNo(o.optBoolean("IMPS", false)), Result.INFO));
        return out;
    }

    private static void add(List<Result> out, String label, String value) {
        if (value != null && !value.trim().isEmpty() && !"null".equals(value)) {
            out.add(new Result(label, value.trim(), Result.INFO));
        }
    }

    private static String yesNo(boolean b) {
        return b ? "supported" : "not listed";
    }
}
