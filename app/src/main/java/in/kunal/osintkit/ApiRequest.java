package in.kunal.osintkit;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One saved API request. */
public class ApiRequest {

    public String id;
    public String name;
    public String method = "GET";
    public String url = "";
    public String body = "";
    public long updated;
    public final List<Header> headers = new ArrayList<>();

    public static class Header {
        public String key = "";
        public String value = "";

        public Header() {
        }

        public Header(String key, String value) {
            this.key = key == null ? "" : key;
            this.value = value == null ? "" : value;
        }
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id == null ? "" : id);
            o.put("name", name == null ? "" : name);
            o.put("method", method == null ? "GET" : method);
            o.put("url", url == null ? "" : url);
            o.put("body", body == null ? "" : body);
            o.put("updated", updated);
            JSONArray arr = new JSONArray();
            for (Header h : headers) {
                if (h.key == null || h.key.trim().isEmpty()) {
                    continue;
                }
                JSONObject ho = new JSONObject();
                ho.put("k", h.key);
                ho.put("v", h.value == null ? "" : h.value);
                arr.put(ho);
            }
            o.put("headers", arr);
        } catch (Exception ignored) {
            // JSONObject.put on strings cannot fail here
        }
        return o;
    }

    public static ApiRequest fromJson(JSONObject o) {
        ApiRequest r = new ApiRequest();
        r.id = o.optString("id", "");
        r.name = o.optString("name", "");
        r.method = o.optString("method", "GET");
        r.url = o.optString("url", "");
        r.body = o.optString("body", "");
        r.updated = o.optLong("updated", 0L);
        JSONArray arr = o.optJSONArray("headers");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject ho = arr.optJSONObject(i);
                if (ho != null) {
                    r.headers.add(new Header(ho.optString("k", ""), ho.optString("v", "")));
                }
            }
        }
        return r;
    }

    public String displayName() {
        if (name != null && !name.trim().isEmpty()) {
            return name.trim();
        }
        String u = url == null ? "" : url.replaceFirst("^https?://", "");
        if (u.length() > 38) {
            u = u.substring(0, 38) + "…";
        }
        return method + "  " + u;
    }
}
