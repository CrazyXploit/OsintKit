package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import in.kunal.osintkit.Result;

/**
 * Decodes an Indian number plate: state, RTO code, series and number.
 * Owner details live in VAHAN and are not public, so this reads the plate only.
 */
public final class VehicleRto {

    private static final Map<String, String> STATES = new LinkedHashMap<>();

    static {
        STATES.put("AN", "Andaman & Nicobar Islands");
        STATES.put("AP", "Andhra Pradesh");
        STATES.put("AR", "Arunachal Pradesh");
        STATES.put("AS", "Assam");
        STATES.put("BR", "Bihar");
        STATES.put("CG", "Chhattisgarh");
        STATES.put("CH", "Chandigarh");
        STATES.put("DD", "Daman & Diu");
        STATES.put("DL", "Delhi");
        STATES.put("DN", "Dadra & Nagar Haveli");
        STATES.put("GA", "Goa");
        STATES.put("GJ", "Gujarat");
        STATES.put("HP", "Himachal Pradesh");
        STATES.put("HR", "Haryana");
        STATES.put("JH", "Jharkhand");
        STATES.put("JK", "Jammu & Kashmir");
        STATES.put("KA", "Karnataka");
        STATES.put("KL", "Kerala");
        STATES.put("LA", "Ladakh");
        STATES.put("LD", "Lakshadweep");
        STATES.put("MH", "Maharashtra");
        STATES.put("ML", "Meghalaya");
        STATES.put("MN", "Manipur");
        STATES.put("MP", "Madhya Pradesh");
        STATES.put("MZ", "Mizoram");
        STATES.put("NL", "Nagaland");
        STATES.put("OD", "Odisha");
        STATES.put("OR", "Odisha (old code)");
        STATES.put("PB", "Punjab");
        STATES.put("PY", "Puducherry");
        STATES.put("RJ", "Rajasthan");
        STATES.put("SK", "Sikkim");
        STATES.put("TG", "Telangana");
        STATES.put("TS", "Telangana");
        STATES.put("TN", "Tamil Nadu");
        STATES.put("TR", "Tripura");
        STATES.put("UA", "Uttarakhand");
        STATES.put("UK", "Uttarakhand");
        STATES.put("UP", "Uttar Pradesh");
        STATES.put("WB", "West Bengal");
    }

    private VehicleRto() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String plate = input.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        if (plate.isEmpty()) {
            throw new IllegalArgumentException("Enter a registration number, e.g. KA01AB1234");
        }

        List<Result> out = new ArrayList<>();
        out.add(new Result("Plate", plate, Result.OK));

        if (plate.matches("^\\d{2}BH\\d{4}[A-Z]{1,2}$")) {
            out.add(new Result("Format", "Bharat (BH) series", Result.OK));
            out.add(new Result("Year of registration", "20" + plate.substring(0, 2), Result.INFO));
            out.add(new Result("Number", plate.substring(4, 8), Result.INFO));
            out.add(new Result("Series", plate.substring(8), Result.INFO));
            out.add(new Result("Note",
                    "BH plates are tied to the person, not the state, and move between states.",
                    Result.WARN));
            return out;
        }

        Matcher m = Pattern.compile("^([A-Z]{2})(\\d{1,2})([A-Z]{0,3})(\\d{1,4})$").matcher(plate);
        if (!m.matches()) {
            throw new IllegalArgumentException(
                    "That is not a standard plate. Expected something like KA01AB1234, "
                            + "DL8CAF5030 or 21BH1234AA.");
        }

        String stateCode = m.group(1);
        String rtoCode = m.group(2);
        String series = m.group(3);
        String number = m.group(4);

        String state = STATES.get(stateCode);
        out.add(new Result("State code", stateCode, Result.INFO));
        out.add(new Result("State", state == null ? "unknown code" : state,
                state == null ? Result.WARN : Result.OK));
        out.add(new Result("RTO code", stateCode + rtoCode, Result.INFO));
        out.add(new Result("RTO", "office " + rtoCode + " in " + (state == null ? "that state" : state),
                Result.INFO));
        out.add(new Result("Series", series.isEmpty() ? "(none)" : series, Result.INFO));
        out.add(new Result("Vehicle number", number, Result.INFO));
        out.add(new Result("Normalised", stateCode + rtoCode + series + number, Result.OK));

        out.add(new Result("What this is not",
                "Owner name, address and insurance are not public. VAHAN/mParivahan show them "
                        + "only to the owner or with a paid request.", Result.WARN));
        return out;
    }
}
