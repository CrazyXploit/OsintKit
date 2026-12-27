package in.kunal.osintkit.modules;

import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import in.kunal.osintkit.Result;

/**
 * Pulls every printable string out of an APK and runs a set of secret/endpoint
 * rules over them (the APKLeaks rule set), reporting what it finds.
 */
public final class ApkSecrets {

    private static final int MAX_STRINGS_CHARS = 12_000_000;
    private static final int MAX_MATCHES_PER_RULE = 15;

    private static final String[][] RULES = {
            {"Google API key", "AIza[0-9A-Za-z\\-_]{35}"},
            {"AWS access key", "(AKIA|ASIA|AGPA|AIDA|AROA|AIPA|ANPA|ANVA)[A-Z0-9]{16}"},
            {"AWS secret key", "(?i)aws.{0,20}(secret|private).{0,20}['\"][0-9a-zA-Z/+=]{40}['\"]"},
            {"Firebase URL", "[a-z0-9.-]+\\.firebaseio\\.com"},
            {"Firebase project", "[a-z0-9-]+\\.firebaseapp\\.com"},
            {"Google OAuth client", "[0-9]+-[0-9a-z]{32}\\.apps\\.googleusercontent\\.com"},
            {"Google OAuth token", "ya29\\.[0-9A-Za-z\\-_]+"},
            {"Stripe key", "sk_live_[0-9a-zA-Z]{24}"},
            {"Stripe restricted key", "rk_live_[0-9a-zA-Z]{24}"},
            {"Slack token", "xox[pboa]-[0-9]{12}-[0-9]{12}-[0-9]{12}-[a-z0-9]{32}"},
            {"Slack webhook", "https://hooks\\.slack\\.com/services/T[a-zA-Z0-9_]{8}/B[a-zA-Z0-9_]{8}/[a-zA-Z0-9_]{24}"},
            {"Discord bot token", "[NMO][a-zA-Z0-9]{23}\\.[a-zA-Z0-9-_]{6}\\.[a-zA-Z0-9-_]{27}"},
            {"Facebook token", "EAACEdEose0cBA[0-9A-Za-z]+"},
            {"Mailgun key", "key-[0-9a-zA-Z]{32}"},
            {"Mailchimp key", "[0-9a-f]{32}-us[0-9]{1,2}"},
            {"Twilio key", "SK[0-9a-fA-F]{32}"},
            {"Square token", "sq0atp-[0-9A-Za-z\\-_]{22}"},
            {"Braintree token", "access_token\\$production\\$[0-9a-z]{16}\\$[0-9a-f]{32}"},
            {"Bearer token", "(?i)bearer\\s[a-zA-Z0-9_\\-:.]{16,}"},
            {"Credentials in URL", "[a-zA-Z]{3,10}://[^/\\s:@]{3,20}:[^/\\s:@]{3,20}@[^\\s\"']+"},
            {"RSA private key", "-----BEGIN RSA PRIVATE KEY-----"},
            {"EC private key", "-----BEGIN EC PRIVATE KEY-----"},
            {"PGP private key", "-----BEGIN PGP PRIVATE KEY BLOCK-----"},
            {"Generic secret", "(?i)(secret|api[_-]?key|token).{0,15}['\"][0-9a-zA-Z]{24,45}['\"]"},
            {"JWT", "eyJ[A-Za-z0-9_\\-]{10,}\\.[A-Za-z0-9_\\-]{10,}\\.[A-Za-z0-9_\\-]{10,}"},
            {"Email address", "[a-zA-Z0-9_.+-]+@[a-zA-Z0-9-]+\\.[a-zA-Z]{2,}"},
            {"URL / endpoint", "https?://[^\\s\"'<>\\\\]{6,120}"}
    };

    private ApkSecrets() {
    }

    public static List<Result> run(Context ctx, String uriString) throws Exception {
        Uri uri = Uri.parse(uriString);
        File tmp = new File(ctx.getCacheDir(), "apksecrets.apk");

        try (InputStream in = ctx.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(tmp)) {
            if (in == null) {
                throw new Exception("Could not open that file");
            }
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
        }

        StringBuilder corpus = new StringBuilder();
        int entries = 0;

        try (ZipFile zip = new ZipFile(tmp)) {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) {
                    continue;
                }
                String name = e.getName().toLowerCase(Locale.US);
                if (name.startsWith("meta-inf/")) {
                    continue;
                }
                if (e.getSize() > 12_000_000L) {
                    continue;
                }
                entries++;
                byte[] data = readAll(zip.getInputStream(e), 4_000_000);
                extractStrings(data, corpus);
                if (corpus.length() > MAX_STRINGS_CHARS) {
                    break;
                }
            }
        }

        String text = corpus.toString();
        List<Result> out = new ArrayList<>();
        out.add(new Result("Entries scanned", String.valueOf(entries), Result.INFO));
        out.add(new Result("Strings extracted", String.format(Locale.US, "%,d", text.length()), Result.INFO));

        int total = 0;
        for (String[] rule : RULES) {
            Set<String> found = new LinkedHashSet<>();
            Matcher m = Pattern.compile(rule[1]).matcher(text);
            while (m.find() && found.size() < MAX_MATCHES_PER_RULE) {
                String v = m.group().trim();
                if (v.length() > 6) {
                    found.add(v);
                }
            }
            if (found.isEmpty()) {
                continue;
            }
            total += found.size();
            for (String v : found) {
                String shown = v.length() > 140 ? v.substring(0, 140) + "…" : v;
                int kind = rule[0].startsWith("URL") || rule[0].startsWith("Email") || rule[0].startsWith("Firebase")
                        ? Result.INFO : Result.WARN;
                out.add(new Result(rule[0], shown, kind));
            }
        }

        if (total == 0) {
            out.add(new Result("Result", "no known secret patterns matched", Result.INFO));
        }
        return out;
    }

    private static byte[] readAll(InputStream in, int cap) throws Exception {
        try (InputStream i = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = i.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > cap) {
                    break;
                }
            }
            return bos.toByteArray();
        }
    }

    private static void extractStrings(byte[] data, StringBuilder out) {
        StringBuilder cur = new StringBuilder();
        for (byte b : data) {
            int c = b & 0xFF;
            if (c >= 32 && c < 127) {
                cur.append((char) c);
            } else {
                if (cur.length() >= 8) {
                    out.append(cur).append('\n');
                }
                cur.setLength(0);
            }
        }
        if (cur.length() >= 8) {
            out.append(cur).append('\n');
        }
    }
}
