package in.kunal.osintkit.modules;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import in.kunal.osintkit.RawLog;
import in.kunal.osintkit.Result;

/**
 * Reads an APK, APKM, XAPK or APKS and reports what is inside it: package identity,
 * signature certificate, DEX headers, native libraries and the entry list.
 *
 * <p>Read-only. Nothing here modifies, repacks, resigns or runs the archive — it
 * opens it as a zip, reads headers and deletes the temporary copy afterwards.
 */
public final class ApkAnalyser {

    private static final int MAX_DEX = 20;
    private static final int MAX_LIBS = 30;
    private static final int MAX_PERMS = 40;
    private static final int MAX_ENTRIES_IN_RAW = 400;

    private ApkAnalyser() {
    }

    public static List<Result> run(Context ctx, String uriString) throws Exception {
        Uri uri = Uri.parse(uriString);
        List<Result> out = new ArrayList<>();

        File temp = new File(ctx.getCacheDir(), "apk-inspect.bin");
        try {
            long bytes = copyTo(ctx, uri, temp);
            if (bytes <= 0) {
                throw new IllegalArgumentException("Could not read that file.");
            }

            out.add(new Result("File", nameOf(ctx, uri), Result.OK));
            out.add(new Result("Size", human(bytes), Result.INFO));

            String[] hashes = hashes(temp);
            out.add(new Result("SHA-256", hashes[0], Result.OK));
            out.add(new Result("SHA-1", hashes[1], Result.INFO));
            out.add(new Result("MD5", hashes[2], Result.INFO));

            if (!isZip(temp)) {
                out.add(new Result("Not an archive",
                        "This is not a zip container, so it is not an APK, APKM, XAPK or APKS.",
                        Result.BAD));
                return out;
            }

            ZipFile zip = new ZipFile(temp);
            try {
                inspect(ctx, temp, zip, out);
            } finally {
                zip.close();
            }
            return out;
        } finally {
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
        }
    }

    // ------------------------------------------------------------------ core ---

    private static void inspect(Context ctx, File file, ZipFile zip, List<Result> out) {
        List<ZipEntry> entries = new ArrayList<>();
        Enumeration<? extends ZipEntry> en = zip.entries();
        while (en.hasMoreElements()) {
            entries.add(en.nextElement());
        }
        out.add(new Result("Entries", entries.size() + " files inside", Result.INFO));

        List<ZipEntry> dex = new ArrayList<>();
        List<ZipEntry> libs = new ArrayList<>();
        List<ZipEntry> nestedApks = new ArrayList<>();
        long resBytes = 0;
        long assetBytes = 0;
        int resCount = 0;
        int assetCount = 0;
        boolean hasInfoJson = false;
        boolean hasManifestJson = false;
        boolean hasToc = false;

        for (ZipEntry e : entries) {
            String n = e.getName();
            String lower = n.toLowerCase(Locale.US);
            if (lower.endsWith(".dex") && !lower.contains("/")) {
                dex.add(e);
            } else if (lower.startsWith("lib/") && lower.endsWith(".so")) {
                libs.add(e);
            } else if (lower.endsWith(".apk")) {
                nestedApks.add(e);
            } else if (lower.startsWith("res/")) {
                resCount++;
                resBytes += Math.max(0, e.getSize());
            } else if (lower.startsWith("assets/")) {
                assetCount++;
                assetBytes += Math.max(0, e.getSize());
            }
            if (lower.endsWith("info.json")) {
                hasInfoJson = true;
            }
            if (lower.endsWith("manifest.json")) {
                hasManifestJson = true;
            }
            if (lower.endsWith("toc.pb")) {
                hasToc = true;
            }
        }

        String kind;
        if (!nestedApks.isEmpty()) {
            if (hasInfoJson) {
                kind = "APKM bundle";
            } else if (hasManifestJson) {
                kind = "XAPK bundle";
            } else if (hasToc) {
                kind = "APKS / app bundle";
            } else {
                kind = "Split APK bundle";
            }
        } else if (dex.isEmpty()) {
            kind = "Zip, but no classes.dex — not an installable APK";
        } else {
            kind = "Single APK";
        }
        out.add(new Result("Container", kind, dex.isEmpty() && nestedApks.isEmpty()
                ? Result.WARN : Result.OK));

        if (!nestedApks.isEmpty()) {
            out.add(new Result("Split APKs inside", nestedApks.size() + " (base + config splits)",
                    Result.INFO));
            int shown = 0;
            for (ZipEntry e : nestedApks) {
                out.add(new Result("apk", e.getName() + "  ·  " + human(Math.max(0, e.getSize())),
                        Result.INFO));
                if (++shown >= 12) {
                    out.add(new Result("…", (nestedApks.size() - shown) + " more", Result.INFO));
                    break;
                }
            }
            out.add(new Result("Note",
                    "A bundle has no single manifest. Open the base.apk inside it for package details.",
                    Result.INFO));
        }

        packageInfo(ctx, file, out);
        signature(ctx, file, zip, out);

        out.add(new Result("DEX files", dex.size() + "  ·  " + human(sum(dex)), Result.OK));
        int shownDex = 0;
        for (ZipEntry e : dex) {
            out.add(new Result(e.getName(), dexSummary(zip, e), Result.INFO));
            if (++shownDex >= MAX_DEX) {
                out.add(new Result("…", (dex.size() - shownDex) + " more dex files", Result.INFO));
                break;
            }
        }

        out.add(new Result("Native libraries", libs.size() + "  ·  " + human(sum(libs)), Result.INFO));
        int shownLib = 0;
        for (ZipEntry e : libs) {
            out.add(new Result(abiOf(e.getName()), elfSummary(zip, e), Result.INFO));
            if (++shownLib >= MAX_LIBS) {
                out.add(new Result("…", (libs.size() - shownLib) + " more libraries", Result.INFO));
                break;
            }
        }

        out.add(new Result("Resources", resCount + " files  ·  " + human(resBytes), Result.INFO));
        out.add(new Result("Assets", assetCount + " files  ·  " + human(assetBytes), Result.INFO));

        StringBuilder raw = new StringBuilder();
        for (ZipEntry e : entries) {
            if (raw.length() > 60_000 || MAX_ENTRIES_IN_RAW <= 0) {
                break;
            }
            raw.append(e.isDirectory() ? "[dir] " : String.format(Locale.US, "%9d ", e.getSize()))
                    .append(e.getName()).append('\n');
        }
        RawLog.note("zip", "Entry list (" + entries.size() + ")", raw.toString().trim());
    }

    // -------------------------------------------------------------- package ---

    private static void packageInfo(Context ctx, File file, List<Result> out) {
        PackageManager pm = ctx.getPackageManager();
        PackageInfo pi;
        try {
            int flags = PackageManager.GET_PERMISSIONS | PackageManager.GET_SIGNATURES;
            pi = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
        } catch (Exception e) {
            out.add(new Result("Manifest", "could not be read: " + e.getMessage(), Result.WARN));
            return;
        }
        if (pi == null) {
            out.add(new Result("Manifest",
                    "not readable as a single APK (a bundle needs its base.apk opened instead)",
                    Result.WARN));
            return;
        }

        out.add(new Result("Package", pi.packageName, Result.OK));
        out.add(new Result("Version",
                (pi.versionName == null ? "?" : pi.versionName) + "  (" + pi.versionCode + ")",
                Result.INFO));

        ApplicationInfo ai = pi.applicationInfo;
        if (ai != null) {
            out.add(new Result("Min / target SDK",
                    ai.minSdkVersion + " / " + ai.targetSdkVersion, Result.INFO));
            boolean debuggable = (ai.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            out.add(new Result("Debuggable", debuggable ? "YES — a debug build" : "no",
                    debuggable ? Result.WARN : Result.OK));
            boolean backup = (ai.flags & ApplicationInfo.FLAG_ALLOW_BACKUP) != 0;
            out.add(new Result("Backup allowed", backup ? "yes — data can be pulled off" : "no",
                    backup ? Result.WARN : Result.OK));
            boolean testOnly = (ai.flags & ApplicationInfo.FLAG_TEST_ONLY) != 0;
            if (testOnly) {
                out.add(new Result("Test only", "yes", Result.WARN));
            }
        }

        String[] perms = pi.requestedPermissions;
        if (perms != null && perms.length > 0) {
            out.add(new Result("Permissions", perms.length + " requested", Result.INFO));
            int shown = 0;
            for (String p : perms) {
                boolean risky = p.contains("LOCATION") || p.contains("CONTACTS")
                        || p.contains("SMS") || p.contains("CALL") || p.contains("CAMERA")
                        || p.contains("RECORD_AUDIO") || p.contains("STORAGE")
                        || p.contains("QUERY_ALL_PACKAGES") || p.contains("SYSTEM_ALERT_WINDOW");
                out.add(new Result(risky ? "sensitive permission" : "permission",
                        p.replace("android.permission.", ""), risky ? Result.WARN : Result.INFO));
                if (++shown >= MAX_PERMS) {
                    out.add(new Result("…", (perms.length - shown) + " more", Result.INFO));
                    break;
                }
            }
        } else {
            out.add(new Result("Permissions", "none requested", Result.INFO));
        }
    }

    // ------------------------------------------------------------ signature ---

    private static void signature(Context ctx, File file, ZipFile zip, List<Result> out) {
        boolean printed = false;

        PackageManager pm = ctx.getPackageManager();
        try {
            PackageInfo pi = pm.getPackageArchiveInfo(file.getAbsolutePath(),
                    PackageManager.GET_SIGNATURES);
            if (pi != null && pi.signatures != null && pi.signatures.length > 0) {
                for (Signature s : pi.signatures) {
                    printed |= printCert(s.toByteArray(), out);
                }
            }
        } catch (Exception ignored) {
            // fall through to META-INF
        }

        if (!printed) {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                String n = e.getName().toUpperCase(Locale.US);
                if (n.startsWith("META-INF/") && (n.endsWith(".RSA") || n.endsWith(".DSA")
                        || n.endsWith(".EC"))) {
                    try {
                        printed |= printCert(readAll(zip.getInputStream(e)), out);
                    } catch (Exception ignored) {
                        // try the next one
                    }
                }
            }
        }

        boolean block = hasSigningBlock(file);
        if (block) {
            out.add(new Result("APK Signing Block", "present (v2/v3 signature)", Result.OK));
        }
        if (!printed) {
            out.add(new Result("Certificate",
                    block
                            ? "signed with the v2/v3 block only — the certificate is inside the "
                            + "signing block and needs full APK verification to read"
                            : "no signature certificate found — this archive is unsigned",
                    block ? Result.INFO : Result.BAD));
        }
    }

    private static boolean printCert(byte[] der, List<Result> out) {
        try {
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            X509Certificate cert = (X509Certificate) cf.generateCertificate(
                    new java.io.ByteArrayInputStream(der));
            out.add(new Result("Signer", cert.getSubjectX500Principal().getName(), Result.OK));
            out.add(new Result("Issuer", cert.getIssuerX500Principal().getName(), Result.INFO));
            out.add(new Result("Valid from", cert.getNotBefore().toString(), Result.INFO));
            out.add(new Result("Valid until", cert.getNotAfter().toString(), Result.INFO));
            out.add(new Result("Self-signed",
                    cert.getSubjectX500Principal().equals(cert.getIssuerX500Principal())
                            ? "yes — typical of a repackaged build" : "no",
                    cert.getSubjectX500Principal().equals(cert.getIssuerX500Principal())
                            ? Result.WARN : Result.INFO));
            out.add(new Result("Cert SHA-256",
                    hex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded())),
                    Result.OK));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Looks for the "APK Sig Block 42" magic that marks a v2/v3 signature. */
    private static boolean hasSigningBlock(File file) {
        try (FileInputStream in = new FileInputStream(file)) {
            long size = file.length();
            long start = Math.max(0, size - 128 * 1024);
            in.skip(start);
            byte[] tail = readAll(in);
            byte[] magic = "APK Sig Block 42".getBytes("UTF-8");
            outer:
            for (int i = 0; i <= tail.length - magic.length; i++) {
                for (int j = 0; j < magic.length; j++) {
                    if (tail[i + j] != magic[j]) {
                        continue outer;
                    }
                }
                return true;
            }
        } catch (Exception ignored) {
            // unreadable tail
        }
        return false;
    }

    // ------------------------------------------------------------------ dex ---

    /** Reads the 0x70-byte DEX header: version and the id-table counts. */
    private static String dexSummary(ZipFile zip, ZipEntry e) {
        try (InputStream in = zip.getInputStream(e)) {
            byte[] h = readN(in, 0x68);
            if (h.length < 0x64) {
                return "too small to be a dex";
            }
            String magic = new String(h, 0, 4, "US-ASCII");
            if (!"dex\n".equals(magic)) {
                return "not a dex file";
            }
            String version = new String(h, 4, 3, "US-ASCII");
            // DEX header, little-endian: each id table is a size followed by an offset.
            int strings = le32(h, 0x38);
            int types = le32(h, 0x40);
            int protos = le32(h, 0x48);
            int fields = le32(h, 0x50);
            int methods = le32(h, 0x58);
            int classes = le32(h, 0x60);
            StringBuilder sb = new StringBuilder();
            sb.append(human(e.getSize())).append("  ·  dex ").append(version);
            sb.append("  ·  ").append(fmt(classes)).append(" classes");
            sb.append("  ·  ").append(fmt(methods)).append(" methods");
            sb.append("  ·  ").append(fmt(fields)).append(" fields");
            sb.append("  ·  ").append(fmt(strings)).append(" strings");
            if (protos > 0) {
                sb.append("  ·  ").append(fmt(protos)).append(" protos");
            }
            if (types > 0) {
                sb.append("  ·  ").append(fmt(types)).append(" types");
            }
            return sb.toString();
        } catch (Exception ex) {
            return "header unreadable: " + ex.getMessage();
        }
    }

    // ------------------------------------------------------------------ elf ---

    /** Reads the ELF header of a .so: 32/64-bit and the machine type. */
    private static String elfSummary(ZipFile zip, ZipEntry e) {
        String base = e.getName() + "  ·  " + human(e.getSize());
        try (InputStream in = zip.getInputStream(e)) {
            byte[] h = readN(in, 20);
            if (h.length < 20 || (h[0] & 0xFF) != 0x7F || h[1] != 'E' || h[2] != 'L' || h[3] != 'F') {
                return base + "  ·  not an ELF file";
            }
            int bits = h[4] == 2 ? 64 : 32;
            int machine = (h[0x12] & 0xFF) | ((h[0x13] & 0xFF) << 8);
            String arch;
            switch (machine) {
                case 0x28:
                    arch = "ARM";
                    break;
                case 0xB7:
                    arch = "AArch64";
                    break;
                case 0x03:
                    arch = "x86";
                    break;
                case 0x3E:
                    arch = "x86-64";
                    break;
                case 0x08:
                    arch = "MIPS";
                    break;
                default:
                    arch = "machine 0x" + Integer.toHexString(machine);
                    break;
            }
            return base + "  ·  ELF " + bits + "-bit  ·  " + arch;
        } catch (Exception ex) {
            return base + "  ·  header unreadable";
        }
    }

    private static String abiOf(String path) {
        String[] parts = path.split("/");
        return parts.length > 1 ? parts[1] : "lib";
    }

    // ---------------------------------------------------------------- utils ---

    private static long copyTo(Context ctx, Uri uri, File dest) throws Exception {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) {
            return -1;
        }
        long total = 0;
        try (FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                total += n;
            }
        } finally {
            in.close();
        }
        return total;
    }

    private static String nameOf(Context ctx, Uri uri) {
        try (android.database.Cursor c = ctx.getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) {
                    String v = c.getString(i);
                    if (v != null) {
                        return v;
                    }
                }
            }
        } catch (Exception ignored) {
            // provider does not expose a name
        }
        String last = uri.getLastPathSegment();
        return last == null ? "archive" : last;
    }

    private static String[] hashes(File f) throws Exception {
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
        MessageDigest md5 = MessageDigest.getInstance("MD5");
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                sha256.update(buf, 0, n);
                sha1.update(buf, 0, n);
                md5.update(buf, 0, n);
            }
        }
        return new String[]{hex(sha256.digest()), hex(sha1.digest()), hex(md5.digest())};
    }

    private static boolean isZip(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[4];
            return in.read(b) == 4 && b[0] == 'P' && b[1] == 'K';
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] readN(InputStream in, int n) throws Exception {
        byte[] buf = new byte[n];
        int read = 0;
        while (read < n) {
            int r = in.read(buf, read, n - read);
            if (r <= 0) {
                break;
            }
            read += r;
        }
        if (read == n) {
            return buf;
        }
        byte[] shortBuf = new byte[read];
        System.arraycopy(buf, 0, shortBuf, 0, read);
        return shortBuf;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
            if (bos.size() > 4_000_000) {
                break;
            }
        }
        in.close();
        return bos.toByteArray();
    }

    private static int le32(byte[] b, int off) {
        if (b.length < off + 4) {
            return 0;
        }
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    private static String fmt(int v) {
        return String.format(Locale.US, "%,d", v);
    }

    private static long sum(List<ZipEntry> list) {
        long total = 0;
        for (ZipEntry e : list) {
            total += Math.max(0, e.getSize());
        }
        return total;
    }

    private static String human(long bytes) {
        if (bytes < 0) {
            return "unknown";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.US, "%.2f MB", bytes / 1048576.0);
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
