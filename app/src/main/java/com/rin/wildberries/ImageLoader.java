package com.rin.wildberries;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Простая загрузка миниатюр товаров с CDN Wildberries.
 * Номер сервера (basket-NN) зависит от id товара и со временем меняется,
 * поэтому берём оценку по таблице и при промахе подбираем соседние номера.
 */
final class ImageLoader {

    private static final LruCache<Long, Bitmap> CACHE =
            new LruCache<Long, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 8)) {
                @Override
                protected int sizeOf(Long key, Bitmap value) {
                    return value.getByteCount();
                }
            };

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ConcurrentHashMap<Integer, Integer> VOL_HOST = new ConcurrentHashMap<>();
    private static volatile int lastGood = 0;

    private static final int[] BOUNDS = {
            143, 287, 431, 719, 1007, 1061, 1115, 1169, 1313, 1601, 1655, 1919, 2045, 2189,
            2405, 2621, 2837, 3053, 3269, 3485, 3701, 3917, 4133, 4349, 4565, 4877, 5189,
            5501, 5813, 6125, 6437, 6749, 7061, 7373, 7685, 7997, 8309, 8741, 9173
    };

    private ImageLoader() {
    }

    static void load(final ImageView iv, final long id) {
        iv.setTag(Long.valueOf(id));
        Bitmap cached = CACHE.get(Long.valueOf(id));
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        iv.setImageDrawable(null);
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bm = fetch(id);
                if (bm == null) {
                    return;
                }
                CACHE.put(Long.valueOf(id), bm);
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        Object tag = iv.getTag();
                        if (tag instanceof Long && ((Long) tag).longValue() == id) {
                            iv.setImageBitmap(bm);
                        }
                    }
                });
            }
        });
    }

    private static int estimate(int vol) {
        for (int i = 0; i < BOUNDS.length; i++) {
            if (vol <= BOUNDS[i]) {
                return i + 1;
            }
        }
        return 39 + (vol - 9173 + 431) / 432;
    }

    private static List<Integer> candidates(int vol) {
        Set<Integer> set = new LinkedHashSet<>();
        Integer known = VOL_HOST.get(Integer.valueOf(vol));
        if (known != null) {
            set.add(known);
        }
        int est = estimate(vol);
        int good = lastGood;
        set.add(Integer.valueOf(est));
        if (good > 0) {
            set.add(Integer.valueOf(good));
        }
        for (int d = 1; d <= 3; d++) {
            set.add(Integer.valueOf(est + d));
            set.add(Integer.valueOf(est - d));
        }
        if (good > 0) {
            for (int d = 1; d <= 3; d++) {
                set.add(Integer.valueOf(good + d));
                set.add(Integer.valueOf(good - d));
            }
        } else {
            for (int n = 1; n <= 60; n++) {
                set.add(Integer.valueOf(n));
            }
        }
        List<Integer> out = new ArrayList<>();
        for (Integer n : set) {
            if (n.intValue() >= 1 && n.intValue() <= 99) {
                out.add(n);
            }
        }
        return out;
    }

    private static Bitmap fetch(long id) {
        int vol = (int) (id / 100000L);
        int part = (int) (id / 1000L);
        for (Integer n : candidates(vol)) {
            String url = String.format(Locale.US,
                    "https://basket-%02d.wbbasket.ru/vol%d/part%d/%d/images/c246x328/1.webp",
                    n.intValue(), vol, part, id);
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(5000);
                c.setReadTimeout(8000);
                if (c.getResponseCode() == 200) {
                    InputStream in = c.getInputStream();
                    Bitmap bm = BitmapFactory.decodeStream(in);
                    in.close();
                    if (bm != null) {
                        VOL_HOST.put(Integer.valueOf(vol), n);
                        lastGood = n.intValue();
                        return bm;
                    }
                }
            } catch (Exception ignored) {
                // пробуем следующий номер сервера
            } finally {
                if (c != null) {
                    c.disconnect();
                }
            }
        }
        return null;
    }
}
