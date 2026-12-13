package in.kunal.osintkit;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Saved composer requests, kept in SharedPreferences and mirrored to a folder. */
public final class ApiStore {

    private static final String FILE = "osintkit";
    private static final String KEY = "api_requests";

    private ApiStore() {
    }

    public static List<ApiRequest> load(Context ctx) {
        List<ApiRequest> out = new ArrayList<>();
        String raw = prefs(ctx).getString(KEY, "");
        if (raw == null || raw.trim().isEmpty()) {
            return out;
        }
        try {
            JSONArray arr = new JSONObject(raw).optJSONArray("requests");
            if (arr == null) {
                return out;
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    out.add(ApiRequest.fromJson(o));
                }
            }
        } catch (Exception ignored) {
            // corrupt store: start clean rather than crash
        }
        return out;
    }

    public static void save(Context ctx, List<ApiRequest> list) {
        prefs(ctx).edit().putString(KEY, toJson(list)).apply();
    }

    public static String toJson(List<ApiRequest> list) {
        JSONObject root = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            for (ApiRequest r : list) {
                arr.put(r.toJson());
            }
            root.put("version", 1);
            root.put("requests", arr);
        } catch (Exception ignored) {
            // nothing to do
        }
        return root.toString();
    }

    public static List<ApiRequest> fromJson(String raw) {
        List<ApiRequest> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return out;
        }
        try {
            JSONArray arr = new JSONObject(raw).optJSONArray("requests");
            if (arr == null) {
                return out;
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) {
                    out.add(ApiRequest.fromJson(o));
                }
            }
        } catch (Exception ignored) {
            // unreadable file
        }
        return out;
    }

    /** Insert or replace by id. */
    public static void upsert(Context ctx, ApiRequest request) {
        List<ApiRequest> list = load(ctx);
        if (request.id == null || request.id.isEmpty()) {
            request.id = "r" + System.currentTimeMillis();
        }
        request.updated = System.currentTimeMillis();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (request.id.equals(list.get(i).id)) {
                list.set(i, request);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(0, request);
        }
        save(ctx, list);
    }

    public static void delete(Context ctx, String id) {
        List<ApiRequest> list = load(ctx);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                list.remove(i);
                break;
            }
        }
        save(ctx, list);
    }

    /** Adds anything from the backup that is not already here, newest wins. */
    public static int merge(Context ctx, List<ApiRequest> incoming) {
        List<ApiRequest> list = load(ctx);
        int added = 0;
        for (ApiRequest in : incoming) {
            boolean found = false;
            for (ApiRequest existing : list) {
                if (existing.id != null && existing.id.equals(in.id)) {
                    found = true;
                    if (in.updated > existing.updated) {
                        existing.method = in.method;
                        existing.url = in.url;
                        existing.body = in.body;
                        existing.name = in.name;
                        existing.headers.clear();
                        existing.headers.addAll(in.headers);
                        existing.updated = in.updated;
                    }
                    break;
                }
            }
            if (!found) {
                list.add(in);
                added++;
            }
        }
        save(ctx, list);
        return added;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
