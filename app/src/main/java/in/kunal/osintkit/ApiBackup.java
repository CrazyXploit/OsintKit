package in.kunal.osintkit;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Mirrors saved requests into a folder the user picks with the system file
 * picker. App-private storage is wiped on uninstall; a folder on shared storage
 * is not, so the JSON file is still there when the app comes back.
 */
public final class ApiBackup {

    public static final String FILE_NAME = "osintkit-api-requests.json";

    private static final String FILE = "osintkit";
    private static final String KEY = "backup_tree";

    private ApiBackup() {
    }

    public static Uri folder(Context ctx) {
        String raw = prefs(ctx).getString(KEY, "");
        return raw == null || raw.isEmpty() ? null : Uri.parse(raw);
    }

    public static void setFolder(Context ctx, Uri tree) {
        prefs(ctx).edit().putString(KEY, tree == null ? "" : tree.toString()).apply();
    }

    public static void clearFolder(Context ctx) {
        prefs(ctx).edit().remove(KEY).apply();
    }

    /** Writes the list into the chosen folder. Returns false when nothing is set. */
    public static boolean mirror(Context ctx, List<ApiRequest> list) {
        Uri tree = folder(ctx);
        if (tree == null) {
            return false;
        }
        try {
            ContentResolver cr = ctx.getContentResolver();
            Uri doc = findChild(cr, tree, FILE_NAME);
            if (doc == null) {
                doc = DocumentsContract.createDocument(cr, tree, "application/json", FILE_NAME);
            }
            if (doc == null) {
                return false;
            }
            OutputStream os = cr.openOutputStream(doc, "wt");
            if (os == null) {
                return false;
            }
            os.write(ApiStore.toJson(list).getBytes("UTF-8"));
            os.flush();
            os.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Reads the JSON file back out of the chosen folder. Empty when absent. */
    public static List<ApiRequest> read(Context ctx) {
        List<ApiRequest> out = new ArrayList<>();
        Uri tree = folder(ctx);
        if (tree == null) {
            return out;
        }
        try {
            ContentResolver cr = ctx.getContentResolver();
            Uri doc = findChild(cr, tree, FILE_NAME);
            if (doc == null) {
                return out;
            }
            InputStream in = cr.openInputStream(doc);
            if (in == null) {
                return out;
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            in.close();
            return ApiStore.fromJson(new String(bos.toByteArray(), "UTF-8"));
        } catch (Exception e) {
            return out;
        }
    }

    private static Uri findChild(ContentResolver cr, Uri tree, String name) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
                tree, DocumentsContract.getTreeDocumentId(tree));
        Cursor cur = null;
        try {
            cur = cr.query(children, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME
            }, null, null, null);
            if (cur != null) {
                while (cur.moveToNext()) {
                    if (name.equals(cur.getString(1))) {
                        return DocumentsContract.buildDocumentUriUsingTree(tree, cur.getString(0));
                    }
                }
            }
        } catch (Exception ignored) {
            // provider refused the query
        } finally {
            if (cur != null) {
                cur.close();
            }
        }
        return null;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
