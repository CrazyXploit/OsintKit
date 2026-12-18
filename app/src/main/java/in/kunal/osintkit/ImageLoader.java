package in.kunal.osintkit;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Minimal remote image loader: a memory cache, a small thread pool, downsampled
 * decodes and a tag check so a recycled view never shows the wrong picture.
 */
public final class ImageLoader {

    private static final int MAX_EDGE = 720;
    private static final int CACHE_KB = 48 * 1024;

    private static final LruCache<String, Bitmap> CACHE =
            new LruCache<String, Bitmap>(CACHE_KB) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount() / 1024;
                }
            };

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);

    private ImageLoader() {
    }

    public static void load(ImageView view, String url) {
        if (view == null) {
            return;
        }
        if (url == null || url.trim().isEmpty()) {
            view.setTag("");
            view.setImageDrawable(null);
            return;
        }
        view.setTag(url);

        Bitmap cached = CACHE.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);

        POOL.execute(() -> {
            Bitmap bitmap = fetch(url);
            if (bitmap != null) {
                CACHE.put(url, bitmap);
            }
            view.post(() -> {
                if (url.equals(view.getTag())) {
                    view.setImageBitmap(bitmap);
                }
            });
        });
    }

    private static Bitmap fetch(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", Net.UA);
            c.setInstanceFollowRedirects(true);

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = c.getInputStream()) {
                BitmapFactory.decodeStream(in, null, bounds);
            }
            int sample = 1;
            int longest = Math.max(bounds.outWidth, bounds.outHeight);
            while (longest / sample > MAX_EDGE) {
                sample *= 2;
            }

            c.disconnect();
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", Net.UA);

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            try (InputStream in = c.getInputStream()) {
                return BitmapFactory.decodeStream(in, null, options);
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }
}
