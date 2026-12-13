package in.kunal.osintkit.modules;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import in.kunal.osintkit.Result;

/** Guesses what kind of hash a string is from its length and alphabet. */
public final class HashId {

    private HashId() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String h = input.trim();
        if (h.isEmpty()) {
            throw new IllegalArgumentException("Paste a hash.");
        }

        List<Result> out = new ArrayList<>();
        out.add(new Result("Input", h.length() + " chars", Result.INFO));

        if (h.startsWith("$")) {
            prefixed(h, out);
        } else if (h.matches("^[0-9a-fA-F]+$")) {
            hex(h, out);
        } else {
            out.add(new Result("Not a hex hash",
                    "Only hex hashes and $ prefixed hashes are recognised.", Result.WARN));
        }

        if (out.size() == 1) {
            out.add(new Result("No match",
                    "Length " + h.length() + " does not fit a common hash.", Result.WARN));
        }
        return out;
    }

    private static void prefixed(String h, List<Result> out) {
        String low = h.toLowerCase(Locale.US);
        if (low.startsWith("$2a$") || low.startsWith("$2b$") || low.startsWith("$2y$")) {
            out.add(new Result("bcrypt", "cost factor " + cost(low), Result.OK));
        } else if (low.startsWith("$argon2")) {
            out.add(new Result("Argon2", "modern password hash", Result.OK));
        } else if (low.startsWith("$pbkdf2")) {
            out.add(new Result("PBKDF2", "key derivation", Result.OK));
        } else if (low.startsWith("$1$")) {
            out.add(new Result("MD5-crypt (Unix)", "weak — crackable in minutes", Result.WARN));
        } else if (low.startsWith("$5$")) {
            out.add(new Result("SHA-256-crypt (Unix)", "moderate", Result.INFO));
        } else if (low.startsWith("$6$")) {
            out.add(new Result("SHA-512-crypt (Unix)", "moderate", Result.INFO));
        } else if (low.startsWith("$y$") || low.startsWith("$7$")) {
            out.add(new Result("yescrypt (Unix)", "strong", Result.OK));
        } else {
            out.add(new Result("Prefixed hash", "unrecognised prefix " + prefix(low), Result.WARN));
        }
    }

    private static String prefix(String h) {
        int end = h.indexOf('$', 1);
        return end > 0 ? h.substring(0, end) : h.substring(0, Math.min(4, h.length()));
    }

    private static String cost(String h) {
        try {
            return h.substring(4, 6);
        } catch (Exception e) {
            return "?";
        }
    }

    private static void hex(String h, List<Result> out) {
        int len = h.length();
        switch (len) {
            case 8:
                out.add(new Result("CRC-32 / Adler-32", "8 hex chars", Result.INFO));
                break;
            case 16:
                out.add(new Result("MySQL323 / DES / CRC-64", "16 hex chars", Result.INFO));
                break;
            case 24:
                out.add(new Result("MongoDB ObjectId", "24 hex chars", Result.INFO));
                break;
            case 32:
                out.add(new Result("MD5", "most likely", Result.OK));
                out.add(new Result("NTLM / LM (Windows)", "same length as MD5", Result.INFO));
                break;
            case 40:
                out.add(new Result("SHA-1", "most likely", Result.OK));
                out.add(new Result("MySQL5 / RIPEMD-160", "same length", Result.INFO));
                break;
            case 56:
                out.add(new Result("SHA-224", "most likely", Result.OK));
                break;
            case 64:
                out.add(new Result("SHA-256", "most likely", Result.OK));
                out.add(new Result("Keccak-256 / SHA3-256", "same length", Result.INFO));
                break;
            case 96:
                out.add(new Result("SHA-384", "most likely", Result.OK));
                break;
            case 128:
                out.add(new Result("SHA-512", "most likely", Result.OK));
                out.add(new Result("Whirlpool", "same length", Result.INFO));
                break;
            default:
                out.add(new Result("Hex of " + len + " chars",
                        "no common hash has this length", Result.WARN));
        }
        out.add(new Result("Charset", "hexadecimal", Result.INFO));
        out.add(new Result("Note",
                "Length narrows the type but never proves it. Two different hashes can "
                        + "share a length.", Result.WARN));
    }
}
