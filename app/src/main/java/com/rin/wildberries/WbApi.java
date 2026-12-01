package com.rin.wildberries;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Поиск по публичному поисковому API Wildberries (то же, что использует сайт).
 * Это неофициальный интерфейс: адреса версий и формат ответа Wildberries меняет без предупреждения,
 * поэтому перебираем несколько известных вариантов.
 */
final class WbApi {

    static final class ApiException extends Exception {
        ApiException(String message) {
            super(message);
        }
    }

    private static final class RateLimitException extends IOException {
        RateLimitException() {
            super("HTTP 429");
        }
    }

    private static final String[] BASES = {
            "https://search.wb.ru/exactmatch/ru/common/v18/search",
            "https://u-search.wb.ru/exactmatch/ru/common/v18/search",
            "https://search.wb.ru/exactmatch/ru/common/v13/search",
            "https://search.wb.ru/exactmatch/ru/common/v9/search",
            "https://search.wb.ru/exactmatch/ru/common/v5/search",
    };

    /** Сколько страниц по ~100 товаров читаем, чтобы было из чего выбрать 30 лучших. */
    private static final int PAGES = 3;

    private static final String UA = "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36";

    private WbApi() {
    }

    static List<Product> search(String query) throws ApiException {
        String q;
        try {
            q = URLEncoder.encode(query, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new ApiException("кодировка запроса");
        }
        String lastError = "нет ответа";
        for (String base : BASES) {
            List<Product> pool = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            boolean shapeOk = false;
            for (int page = 1; page <= PAGES; page++) {
                String json = null;
                for (int attempt = 0; attempt < 3 && json == null; attempt++) {
                    try {
                        json = httpGet(base + params(page, q));
                    } catch (RateLimitException e) {
                        lastError = "слишком частые запросы (429)";
                        sleep(900L * (attempt + 1));
                    } catch (IOException e) {
                        lastError = String.valueOf(e.getMessage());
                        break;
                    }
                }
                if (json == null) {
                    break;
                }
                List<Product> part = parse(json);
                if (part == null) {
                    lastError = "неожиданный ответ сервера";
                    break;
                }
                shapeOk = true;
                if (part.isEmpty()) {
                    break;
                }
                boolean added = false;
                for (Product p : part) {
                    if (seen.add(p.id)) {
                        pool.add(p);
                        added = true;
                    }
                }
                if (!added) {
                    break; // после последней страницы сервер отдаёт первую снова
                }
            }
            if (!pool.isEmpty() || shapeOk) {
                return pool;
            }
        }
        throw new ApiException(lastError);
    }

    private static String params(int page, String encodedQuery) {
        return "?ab_testing=false&appType=1&curr=rub&dest=-1257786&lang=ru&page=" + page
                + "&query=" + encodedQuery
                + "&resultset=catalog&sort=popular&spp=30&suppressSpellcheck=false";
    }

    private static String httpGet(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "*/*");
            c.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9");
            c.setRequestProperty("Origin", "https://www.wildberries.ru");
            c.setRequestProperty("Referer", "https://www.wildberries.ru/");
            int code = c.getResponseCode();
            if (code == 429) {
                throw new RateLimitException();
            }
            if (code != 200) {
                throw new IOException("HTTP " + code);
            }
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            in.close();
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Возвращает null, если ответ не похож на выдачу (например, HTML-заглушка защиты от ботов). */
    private static List<Product> parse(String json) {
        String s = json.trim();
        if (s.isEmpty() || s.charAt(0) != '{') {
            return null;
        }
        try {
            JSONObject root = new JSONObject(s);
            JSONArray arr = root.optJSONArray("products");
            if (arr == null) {
                JSONObject data = root.optJSONObject("data");
                if (data != null) {
                    arr = data.optJSONArray("products");
                }
            }
            if (arr == null) {
                if (root.has("total") || root.has("metadata")) {
                    return new ArrayList<>();
                }
                return null;
            }
            List<Product> out = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Product p = toProduct(o);
                if (p != null) {
                    out.add(p);
                }
            }
            return out;
        } catch (JSONException e) {
            return null;
        }
    }

    private static Product toProduct(JSONObject o) {
        long id = o.optLong("id", 0);
        if (id <= 0) {
            return null;
        }
        Product p = new Product();
        p.id = id;
        p.name = o.optString("name", "").trim();
        p.brand = o.optString("brand", "").trim();
        p.supplier = o.optString("supplier", "").trim();
        if (p.name.isEmpty()) {
            p.name = p.brand.isEmpty() ? ("Товар " + id) : p.brand;
        }
        p.rating = Math.max(o.optDouble("reviewRating", 0),
                Math.max(o.optDouble("nmReviewRating", 0), o.optDouble("rating", 0)));
        p.feedbacks = Math.max(o.optInt("feedbacks", 0), o.optInt("nmFeedbacks", 0));

        long prod = 0;
        long basic = 0;
        JSONArray sizes = o.optJSONArray("sizes");
        if (sizes != null) {
            for (int i = 0; i < sizes.length() && prod <= 0; i++) {
                JSONObject sz = sizes.optJSONObject(i);
                if (sz == null) {
                    continue;
                }
                JSONObject pr = sz.optJSONObject("price");
                if (pr != null) {
                    prod = pr.optLong("product", 0);
                    if (prod <= 0) {
                        prod = pr.optLong("total", 0);
                    }
                    basic = pr.optLong("basic", 0);
                } else {
                    prod = sz.optLong("salePriceU", 0);
                    basic = sz.optLong("priceU", 0);
                }
            }
        }
        if (prod <= 0) {
            prod = o.optLong("salePriceU", 0);
            basic = o.optLong("priceU", 0);
        }
        // цены приходят в копейках
        p.price = prod / 100.0;
        p.basicPrice = basic / 100.0;
        p.inStock = o.optInt("totalQuantity", -1) != 0;
        return p;
    }
}
