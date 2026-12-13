package in.kunal.osintkit.modules;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.exifinterface.media.ExifInterface;

import java.io.InputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import in.kunal.osintkit.Result;

/** Reads EXIF / XMP metadata out of a picked photo, plus its hashes. */
public final class ExifMeta {

    private static final String[][] TAGS = {
            {"Camera make", ExifInterface.TAG_MAKE},
            {"Camera model", ExifInterface.TAG_MODEL},
            {"Lens", ExifInterface.TAG_LENS_MODEL},
            {"Software", ExifInterface.TAG_SOFTWARE},
            {"Date taken", ExifInterface.TAG_DATETIME_ORIGINAL},
            {"Date digitised", ExifInterface.TAG_DATETIME_DIGITIZED},
            {"Exposure time", ExifInterface.TAG_EXPOSURE_TIME},
            {"Aperture (f)", ExifInterface.TAG_F_NUMBER},
            {"ISO", ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY},
            {"Focal length", ExifInterface.TAG_FOCAL_LENGTH},
            {"Flash", ExifInterface.TAG_FLASH},
            {"Orientation", ExifInterface.TAG_ORIENTATION},
            {"Artist", ExifInterface.TAG_ARTIST},
            {"Copyright", ExifInterface.TAG_COPYRIGHT},
            {"Image description", ExifInterface.TAG_IMAGE_DESCRIPTION},
            {"User comment", ExifInterface.TAG_USER_COMMENT},
            {"Body serial", ExifInterface.TAG_BODY_SERIAL_NUMBER},
            {"Lens serial", ExifInterface.TAG_LENS_SERIAL_NUMBER},
    };

    private ExifMeta() {
    }

    public static List<Result> run(Context ctx, String uriString) throws Exception {
        Uri uri = Uri.parse(uriString);
        ContentResolver cr = ctx.getContentResolver();
        List<Result> out = new ArrayList<>();

        out.add(new Result("File name", displayName(cr, uri), Result.OK));
        out.add(new Result("Size", human(size(cr, uri)), Result.INFO));

        ExifInterface exif;
        try (InputStream in = cr.openInputStream(uri)) {
            if (in == null) {
                throw new IllegalArgumentException("Could not open that file.");
            }
            exif = new ExifInterface(in);
        }

        int found = 0;
        for (String[] tag : TAGS) {
            String v = exif.getAttribute(tag[1]);
            if (v != null && !v.trim().isEmpty()) {
                out.add(new Result(tag[0], v.trim(), Result.INFO));
                found++;
            }
        }

        out.add(new Result("Width × height", dimensions(exif), Result.INFO));

        double[] latLong = exif.getLatLong();
        if (latLong != null) {
            String coords = String.format(Locale.US, "%.6f, %.6f", latLong[0], latLong[1]);
            out.add(new Result("GPS location EMBEDDED", coords, Result.BAD,
                    "https://www.openstreetmap.org/?mlat=" + latLong[0] + "&mlon=" + latLong[1]
                            + "#map=15/" + latLong[0] + "/" + latLong[1]));
            String alt = exif.getAttribute(ExifInterface.TAG_GPS_ALTITUDE);
            if (alt != null) {
                out.add(new Result("GPS altitude", alt, Result.WARN));
            }
        } else {
            out.add(new Result("GPS location", "none embedded", Result.OK));
        }

        if (found == 0 && latLong == null) {
            out.add(new Result("Metadata", "stripped or never present — "
                    + "typical of messaging apps and social uploads.", Result.WARN));
        }

        String[] hashes = hashes(cr, uri);
        out.add(new Result("SHA-256", hashes[0], Result.INFO));
        out.add(new Result("MD5", hashes[1], Result.INFO));
        return out;
    }

    private static String dimensions(ExifInterface exif) {
        String w = exif.getAttribute(ExifInterface.TAG_IMAGE_WIDTH);
        String h = exif.getAttribute(ExifInterface.TAG_IMAGE_LENGTH);
        if (w == null && h == null) {
            return "not recorded";
        }
        return (w == null ? "?" : w) + " × " + (h == null ? "?" : h);
    }

    private static String displayName(ContentResolver cr, Uri uri) {
        try (Cursor c = cr.query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    return c.getString(idx);
                }
            }
        } catch (Exception ignored) {
            // not all providers support this
        }
        return uri.getLastPathSegment() == null ? "unknown" : uri.getLastPathSegment();
    }

    private static long size(ContentResolver cr, Uri uri) {
        try (Cursor c = cr.query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0) {
                    return c.getLong(idx);
                }
            }
        } catch (Exception ignored) {
            // fall through
        }
        return -1;
    }

    private static String human(long bytes) {
        if (bytes < 0) {
            return "unknown";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return (bytes / 1024) + " KB";
        }
        return String.format(Locale.US, "%.2f MB", bytes / 1048576.0);
    }

    private static String[] hashes(ContentResolver cr, Uri uri) {
        try (InputStream in = cr.openInputStream(uri)) {
            if (in == null) {
                return new String[]{"unavailable", "unavailable"};
            }
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            byte[] buf = new byte[16384];
            int n;
            long total = 0;
            while ((n = in.read(buf)) > 0) {
                sha.update(buf, 0, n);
                md5.update(buf, 0, n);
                total += n;
                if (total > 40L * 1024 * 1024) {
                    break;
                }
            }
            return new String[]{hex(sha.digest()), hex(md5.digest())};
        } catch (Exception e) {
            return new String[]{"unavailable", "unavailable"};
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
