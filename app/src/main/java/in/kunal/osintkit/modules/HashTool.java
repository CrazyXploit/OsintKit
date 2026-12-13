package in.kunal.osintkit.modules;

import android.content.Context;
import android.util.Base64;

import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import in.kunal.osintkit.Result;

/** Hashes and common encodings for a piece of text. */
public final class HashTool {

    private HashTool() {
    }

    public static List<Result> run(Context ctx, String input) throws Exception {
        String text = input == null ? "" : input;
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Type the text you want to hash.");
        }

        byte[] bytes = text.getBytes("UTF-8");
        List<Result> out = new ArrayList<>();
        out.add(new Result("Length", text.length() + " chars · " + bytes.length + " bytes", Result.INFO));
        out.add(new Result("MD5", digest("MD5", bytes), Result.INFO));
        out.add(new Result("SHA-1", digest("SHA-1", bytes), Result.WARN));
        out.add(new Result("SHA-256", digest("SHA-256", bytes), Result.OK));
        out.add(new Result("SHA-512", digest("SHA-512", bytes), Result.OK));
        out.add(new Result("Base64", Base64.encodeToString(bytes, Base64.NO_WRAP), Result.INFO));
        out.add(new Result("Base64 (URL-safe)",
                Base64.encodeToString(bytes, Base64.URL_SAFE | Base64.NO_WRAP), Result.INFO));
        out.add(new Result("Hex", toHex(bytes), Result.INFO));
        out.add(new Result("URL encoded", URLEncoder.encode(text, "UTF-8"), Result.INFO));

        try {
            String decoded = new String(Base64.decode(text, Base64.DEFAULT), "UTF-8");
            if (!decoded.isEmpty() && isMostlyPrintable(decoded)) {
                out.add(new Result("Base64 decoded", decoded.trim(), Result.OK));
            }
        } catch (Exception ignored) {
            // input simply was not base64
        }
        return out;
    }

    private static boolean isMostlyPrintable(String s) {
        int printable = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 32 || c == '\n' || c == '\t') {
                printable++;
            }
        }
        return s.length() > 0 && printable * 100 / s.length() > 90;
    }

    private static String digest(String algo, byte[] data) throws Exception {
        return toHex(MessageDigest.getInstance(algo).digest(data));
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
