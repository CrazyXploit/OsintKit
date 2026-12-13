package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import in.kunal.osintkit.Result;

/**
 * Offline checks for Indian identifiers: PAN structure, GSTIN checksum and the
 * payment provider behind a UPI handle. Format checks only — no registry lookup.
 */
public final class TaxIdCheck {

    private static final String GST_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static final Map<String, String> PAN_TYPES = new LinkedHashMap<>();
    private static final Map<String, String> UPI = new LinkedHashMap<>();

    static {
        PAN_TYPES.put("A", "Association of Persons (AOP)");
        PAN_TYPES.put("B", "Body of Individuals (BOI)");
        PAN_TYPES.put("C", "Company");
        PAN_TYPES.put("F", "Firm / LLP");
        PAN_TYPES.put("G", "Government agency");
        PAN_TYPES.put("H", "Hindu Undivided Family (HUF)");
        PAN_TYPES.put("J", "Artificial juridical person");
        PAN_TYPES.put("L", "Local authority");
        PAN_TYPES.put("P", "Individual (person)");
        PAN_TYPES.put("T", "Trust");

        UPI.put("okhdfcbank", "HDFC Bank");
        UPI.put("okicici", "ICICI Bank");
        UPI.put("okaxis", "Axis Bank");
        UPI.put("oksbi", "State Bank of India");
        UPI.put("ybl", "PhonePe (Yes Bank)");
        UPI.put("ibl", "PhonePe (IDFC First)");
        UPI.put("axl", "Amazon Pay (Axis Bank)");
        UPI.put("apl", "Amazon Pay");
        UPI.put("paytm", "Paytm Payments Bank");
        UPI.put("ptyes", "Paytm (Yes Bank)");
        UPI.put("ptsbi", "Paytm (SBI)");
        UPI.put("airtel", "Airtel Payments Bank");
        UPI.put("fbl", "Federal Bank");
        UPI.put("kmbl", "Kotak Mahindra Bank");
        UPI.put("kotak", "Kotak Mahindra Bank");
        UPI.put("jupiteraxis", "Jupiter (Axis Bank)");
        UPI.put("naviaxis", "Navi (Axis Bank)");
        UPI.put("slc", "SBI (slice)");
        UPI.put("yapl", "Amazon Pay (Yes Bank)");
        UPI.put("waaxis", "WhatsApp Pay (Axis)");
        UPI.put("wahdfcbank", "WhatsApp Pay (HDFC)");
        UPI.put("wasbi", "WhatsApp Pay (SBI)");
        UPI.put("superyes", "SuperMoney (Yes Bank)");
        UPI.put("timecosmos", "Time Cosmos (ICICI)");
        UPI.put("axisb", "Axis Bank");
        UPI.put("hdfcbank", "HDFC Bank");
        UPI.put("icici", "ICICI Bank");
        UPI.put("sbi", "State Bank of India");
    }

    private TaxIdCheck() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String raw = input.trim();
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("Enter a PAN, GSTIN or UPI id.");
        }

        if (raw.contains("@") && !raw.contains(" ")) {
            return upi(raw.toLowerCase(Locale.US));
        }

        String id = raw.toUpperCase(Locale.US).replaceAll("\\s", "");

        if (id.matches("^[A-Z]{5}[0-9]{4}[A-Z]$")) {
            return pan(id);
        }
        if (id.length() == 15 && id.matches("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][0-9A-Z]Z[0-9A-Z]$")) {
            return gstin(id);
        }

        throw new IllegalArgumentException(
                "Not a PAN (ABCDE1234F), a 15-character GSTIN, or a UPI id (name@bank).");
    }

    private static List<Result> pan(String id) {
        List<Result> out = new ArrayList<>();
        out.add(new Result("PAN", id, Result.OK));
        out.add(new Result("Format", "valid — 5 letters, 4 digits, 1 letter", Result.OK));

        char type = id.charAt(3);
        String holder = PAN_TYPES.get(String.valueOf(type));
        out.add(new Result("4th character", type + (holder == null ? " — unknown type" : " — " + holder),
                holder == null ? Result.WARN : Result.OK));
        out.add(new Result("5th character",
                id.charAt(4) + " — first letter of the holder's surname (for individuals)",
                Result.INFO));

        int serial = Integer.parseInt(id.substring(5, 9));
        out.add(new Result("Serial", String.valueOf(serial), Result.INFO));
        out.add(new Result("Check digit", String.valueOf(id.charAt(9)), Result.INFO));
        out.add(new Result("Note",
                "Format only. Whether this PAN exists, and whose it is, is only in the "
                        + "Income Tax database.", Result.WARN));
        return out;
    }

    private static List<Result> gstin(String id) {
        List<Result> out = new ArrayList<>();
        out.add(new Result("GSTIN", id, Result.OK));

        String expected = checksumChar(id.substring(0, 14));
        boolean valid = expected.equalsIgnoreCase(id.substring(14));
        out.add(new Result("Checksum", valid ? "valid" : "INVALID — expected " + expected,
                valid ? Result.OK : Result.BAD));

        out.add(new Result("State code", id.substring(0, 2) + " — " + gstState(id.substring(0, 2)),
                Result.INFO));
        out.add(new Result("PAN inside", id.substring(2, 12), Result.INFO));
        char type = id.charAt(12);
        String holder = PAN_TYPES.get(String.valueOf(id.charAt(4)));
        out.add(new Result("Entity number", String.valueOf(type), Result.INFO));
        out.add(new Result("PAN holder type", holder == null ? "unknown" : holder, Result.INFO));
        out.add(new Result("Default character", String.valueOf(id.charAt(13)), Result.INFO));
        return out;
    }

    private static List<Result> upi(String id) {
        List<Result> out = new ArrayList<>();
        int at = id.lastIndexOf('@');
        String handle = id.substring(at + 1);

        out.add(new Result("UPI id", id, Result.OK));
        out.add(new Result("Name part", id.substring(0, at), Result.INFO));
        out.add(new Result("Handle", handle, Result.INFO));

        String bank = UPI.get(handle);
        out.add(new Result("Provider", bank == null ? "unknown handle — could be a bank or an app" : bank,
                bank == null ? Result.WARN : Result.OK));

        out.add(new Result("Note",
                "The handle shows which bank or app issued it, not who owns the account. "
                        + "Never send money to verify an id.", Result.WARN));
        return out;
    }

    /** GSTIN mod-36 check digit. */
    static String checksumChar(String first14) {
        int sum = 0;
        for (int i = 0; i < first14.length(); i++) {
            int value = GST_CHARS.indexOf(Character.toUpperCase(first14.charAt(i)));
            if (value < 0) {
                return "?";
            }
            int factor = (i % 2 == 0) ? 1 : 2;
            int product = value * factor;
            sum += product / 36 + product % 36;
        }
        return String.valueOf(GST_CHARS.charAt((36 - (sum % 36)) % 36));
    }

    static String gstState(String code) {
        String[] states = {
                "Jammu & Kashmir", "Himachal Pradesh", "Punjab", "Chandigarh",
                "Uttarakhand", "Haryana", "Delhi", "Rajasthan", "Uttar Pradesh",
                "Bihar", "Sikkim", "Arunachal Pradesh", "Nagaland", "Manipur",
                "Mizoram", "Tripura", "Meghalaya", "Assam", "West Bengal",
                "Jharkhand", "Odisha", "Chhattisgarh", "Madhya Pradesh", "Gujarat",
                "Daman & Diu", "Dadra & Nagar Haveli", "Maharashtra", "Karnataka",
                "Goa", "Lakshadweep", "Kerala", "Tamil Nadu", "Puducherry",
                "Andaman & Nicobar", "Telangana", "Andhra Pradesh", "Ladakh",
                "Other territory",
        };
        try {
            int n = Integer.parseInt(code);
            if (n >= 1 && n <= states.length) {
                return states[n - 1];
            }
        } catch (Exception ignored) {
            // fall through
        }
        return "unknown";
    }
}
