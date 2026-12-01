package com.rin.wildberries;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Запасной поиск: скрытый WebView открывает сайт Wildberries и делает запросы поиска изнутри
 * страницы, как это делает сам сайт. Настоящий браузерный движок проходит защиту от ботов,
 * которая режет обычные запросы приложения.
 */
final class WbWebSearch {

    interface Callback {
        void onDone(List<Product> pool, String error);
    }

    private final Activity act;
    private final String query;
    private final Callback cb;
    private final Handler main = new Handler(Looper.getMainLooper());
    private WebView wv;
    private boolean started;
    private boolean finished;

    WbWebSearch(Activity act, String query, Callback cb) {
        this.act = act;
        this.query = query;
        this.cb = cb;
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    void start() {
        try {
            wv = new WebView(act);
        } catch (Throwable e) {
            cb.onDone(null, "WebView недоступен: " + e);
            return;
        }
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        wv.setVisibility(View.INVISIBLE);
        act.addContentView(wv, new FrameLayout.LayoutParams(1, 1));
        wv.addJavascriptInterface(new Bridge(), "WbBridge");
        wv.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                if (started || finished) {
                    return;
                }
                started = true;
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        runScript();
                    }
                }, 1500);
            }
        });
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                finish(null, "время ожидания истекло");
            }
        }, 40000);
        wv.loadUrl("https://www.wildberries.ru/");
    }

    private void runScript() {
        if (finished || wv == null) {
            return;
        }
        String js = "(async function(){try{"
                + "var q=encodeURIComponent(" + JSONObject.quote(query) + ");"
                + "var bases=[\"https://search.wb.ru/exactmatch/ru/common/v18/search\","
                + "\"https://search.wb.ru/exactmatch/ru/common/v13/search\","
                + "\"https://search.wb.ru/exactmatch/ru/common/v9/search\"];"
                + "var pages=[];"
                + "for(var b=0;b<bases.length&&pages.length==0;b++){"
                + "for(var p=1;p<=3;p++){"
                + "var u=bases[b]+\"?ab_testing=false&appType=1&curr=rub&dest=-1257786&lang=ru&page=\"+p"
                + "+\"&query=\"+q+\"&resultset=catalog&sort=popular&spp=30&suppressSpellcheck=false\";"
                + "var r=await fetch(u,{credentials:\"include\"});"
                + "var t=await r.text();"
                + "if(t.trim().charAt(0)!==\"{\")break;"
                + "pages.push(t);"
                + "}}"
                + "WbBridge.done(JSON.stringify(pages));"
                + "}catch(e){WbBridge.fail(String(e));}})();";
        wv.evaluateJavascript(js, null);
    }

    private void handle(String json) {
        try {
            JSONArray pages = new JSONArray(json);
            List<Product> pool = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            boolean shapeOk = false;
            for (int i = 0; i < pages.length(); i++) {
                List<Product> part = WbApi.parse(pages.optString(i, ""));
                if (part == null) {
                    continue;
                }
                shapeOk = true;
                for (Product p : part) {
                    if (seen.add(Long.valueOf(p.id))) {
                        pool.add(p);
                    }
                }
            }
            if (!shapeOk) {
                finish(null, "сайт вернул защитную страницу вместо данных");
            } else {
                finish(pool, null);
            }
        } catch (Throwable e) {
            finish(null, "ошибка разбора: " + e);
        }
    }

    private void finish(List<Product> pool, String error) {
        if (finished) {
            return;
        }
        finished = true;
        main.removeCallbacksAndMessages(null);
        if (wv != null) {
            try {
                ViewGroup parent = (ViewGroup) wv.getParent();
                if (parent != null) {
                    parent.removeView(wv);
                }
                wv.destroy();
            } catch (Throwable ignored) {
                // не критично
            }
            wv = null;
        }
        cb.onDone(pool, error);
    }

    private final class Bridge {
        @JavascriptInterface
        public void done(final String json) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    handle(json);
                }
            });
        }

        @JavascriptInterface
        public void fail(final String message) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    finish(null, message);
                }
            });
        }
    }
}
