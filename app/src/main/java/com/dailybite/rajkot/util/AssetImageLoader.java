package com.dailybite.rajkot.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Loads bundled images from assets/images/ and also supports remote https:// image URLs
 * when new dishes are added via GitHub menu.json.
 */
public class AssetImageLoader {

    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(64);
    private static final ExecutorService NET_EXEC = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void load(Context context, ImageView target, String assetName) {
        if (context == null || target == null || assetName == null || assetName.trim().isEmpty()) {
            return;
        }

        String key = assetName.trim();
        target.setTag(key);

        Bitmap cached = CACHE.get(key);
        if (cached != null && !cached.isRecycled()) {
            target.setImageBitmap(cached);
            return;
        }

        if (key.startsWith("http://") || key.startsWith("https://")) {
            NET_EXEC.execute(() -> {
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(key).openConnection();
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(8000);
                    if (conn.getResponseCode() == 200) {
                        try (InputStream is = conn.getInputStream()) {
                            Bitmap bmp = BitmapFactory.decodeStream(is);
                            if (bmp != null) {
                                CACHE.put(key, bmp);
                                MAIN.post(() -> {
                                    if (key.equals(target.getTag())) {
                                        target.setImageBitmap(bmp);
                                    }
                                });
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            });
            return;
        }

        try (InputStream is = context.getAssets().open("images/" + key)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            if ("loader-thali.png".equals(key)) {
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            }
            Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
            if (bmp != null) {
                CACHE.put(key, bmp);
                target.setImageBitmap(bmp);
            }
        } catch (Exception ignored) {
        }
    }
}
