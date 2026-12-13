package in.kunal.osintkit.modules;

import android.content.Context;

import com.google.i18n.phonenumbers.PhoneNumberToCarrierMapper;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberFormat;
import com.google.i18n.phonenumbers.PhoneNumberUtil.PhoneNumberType;
import com.google.i18n.phonenumbers.Phonenumber.PhoneNumber;
import com.google.i18n.phonenumbers.geocoding.PhoneNumberOfflineGeocoder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import in.kunal.osintkit.Result;

/** Offline validation, formatting, carrier and area lookup for a phone number. */
public final class PhoneIntel {

    private PhoneIntel() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String raw = input.trim();
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("Enter a phone number.");
        }

        PhoneNumberUtil util = PhoneNumberUtil.getInstance();
        PhoneNumber pn;
        try {
            pn = util.parse(raw, "IN");
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not parse that number. Try +91XXXXXXXXXX.");
        }

        List<Result> out = new ArrayList<>();
        boolean valid = util.isValidNumber(pn);

        out.add(new Result("Valid number", valid ? "yes" : "no — check the digits",
                valid ? Result.OK : Result.BAD));
        out.add(new Result("E.164", util.format(pn, PhoneNumberFormat.E164), Result.OK));
        out.add(new Result("International", util.format(pn, PhoneNumberFormat.INTERNATIONAL), Result.INFO));
        out.add(new Result("National", util.format(pn, PhoneNumberFormat.NATIONAL), Result.INFO));
        out.add(new Result("RFC 3966 (dialable)", util.format(pn, PhoneNumberFormat.RFC3966), Result.INFO));

        String region = util.getRegionCodeForNumber(pn);
        out.add(new Result("Country code", "+" + pn.getCountryCode()
                + (region == null ? "" : "  (" + region + ")"), Result.INFO));

        PhoneNumberType type = util.getNumberType(pn);
        out.add(new Result("Line type", String.valueOf(type), Result.INFO));

        if (valid) {
            String carrier = PhoneNumberToCarrierMapper.getInstance().getNameForNumber(pn, Locale.ENGLISH);
            out.add(new Result("Carrier (original)",
                    carrier == null || carrier.isEmpty() ? "not in the offline database" : carrier,
                    carrier == null || carrier.isEmpty() ? Result.WARN : Result.OK));

            String geo = PhoneNumberOfflineGeocoder.getInstance()
                    .getDescriptionForNumber(pn, Locale.ENGLISH);
            out.add(new Result("Area", geo == null || geo.isEmpty() ? "unknown" : geo, Result.INFO));
        } else {
            out.add(new Result("Note", "Carrier and area lookups need a valid number.", Result.WARN));
        }

        out.add(new Result("Carrier lookups are ported-aware?",
                "No. Offline data shows the original allocation, not the current operator.",
                Result.WARN));
        return out;
    }
}
