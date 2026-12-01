package com.rin.wildberries;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int LIMIT = 30;
    private static final String WB_PACKAGE = "com.wildberries.ru";
    private static final String[] SORT_LABELS = {"Выгодные", "Дешевле", "Рейтинг"};
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private SharedPreferences sp;
    private int themeIdx;
    private int fontIdx;
    private int sortMode = 0;
    private Palette th;
    private Typeface tf;
    private Typeface tfb;
    private float dens;

    private String query = "";
    private List<Product> pool = null;
    private final List<Product> shown = new ArrayList<>();
    private boolean loading = false;
    private String error = null;
    private int ticket = 0;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private EditText input;
    private ListView list;
    private LinearLayout stateBox;
    private ProgressBar progress;
    private TextView stateText;
    private TextView info;
    private TextView openWeb;
    private final TextView[] chips = new TextView[3];
    private ProductAdapter adapter;

    // ---------------------------------------------------------------- жизненный цикл

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("rin", MODE_PRIVATE);
        themeIdx = clamp(sp.getInt("theme", 0), 0, Palette.ALL.length - 1);
        fontIdx = clamp(sp.getInt("font", 0), 0, Fonts.ALL.length - 1);
        query = sp.getString("q", "");
        dens = getResources().getDisplayMetrics().density;
        buildUi();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    // ---------------------------------------------------------------- построение интерфейса

    private void buildUi() {
        String current = input != null ? input.getText().toString() : query;
        th = Palette.ALL[themeIdx];
        tf = Fonts.regular(this, fontIdx);
        tfb = Fonts.bold(this, fontIdx);
        int[] hc = headerColors();
        getWindow().setStatusBarColor(hc[0]);
        getWindow().setNavigationBarColor(th.bg);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(th.bg);

        // --- шапка
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(12), dp(16));
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, hc);
        float r = dp(24);
        hg.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        header.setBackground(hg);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = tv("Rin-wildberries", 22, 0xFFFFFFFF, true);
        TextView sub = tv("Дёшево и с высоким рейтингом", 12, 0xCCFFFFFF, false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        subLp.topMargin = dp(4);
        titleBox.addView(title);
        titleBox.addView(sub, subLp);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView themeBtn = headerPill("Темы");
        themeBtn.setOnClickListener(v -> showThemes());
        TextView fontBtn = headerPill("Шрифт");
        fontBtn.setOnClickListener(v -> showFonts());
        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        pillLp.leftMargin = dp(8);
        header.addView(themeBtn, pillLp);
        header.addView(fontBtn, pillLp);
        root.addView(header, new LinearLayout.LayoutParams(MATCH, WRAP));

        // --- строка поиска
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(MATCH, WRAP);
        srLp.setMargins(dp(12), dp(14), dp(12), dp(6));

        input = new EditText(this);
        input.setHint("Что найти? Например: наушники");
        input.setHintTextColor(th.dim);
        input.setTextColor(th.text);
        input.setTypeface(tf);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setBackground(roundRect(th.surface2, 14));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setText(current);
        input.setOnEditorActionListener((v, actionId, ev) -> {
            boolean enter = ev != null && ev.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && ev.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                doSearch();
                return true;
            }
            return false;
        });
        searchRow.addView(input, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView go = tv("Найти", 15, th.onAccent, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(roundRect(th.accent, 14));
        go.setPadding(dp(18), dp(12), dp(18), dp(12));
        go.setOnClickListener(v -> doSearch());
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        goLp.leftMargin = dp(8);
        searchRow.addView(go, goLp);
        root.addView(searchRow, srLp);

        // --- переключатель сортировки
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(dp(12), dp(4), dp(12), dp(4));
        for (int i = 0; i < SORT_LABELS.length; i++) {
            final int idx = i;
            TextView chip = tv(SORT_LABELS[i], 13, th.dim, true);
            chip.setPadding(dp(16), dp(8), dp(16), dp(8));
            chip.setOnClickListener(v -> {
                sortMode = idx;
                applySort();
                styleChips();
                refreshState();
                adapter.notifyDataSetChanged();
                list.setSelection(0);
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WRAP, WRAP);
            clp.rightMargin = dp(8);
            chipRow.addView(chip, clp);
            chips[i] = chip;
        }
        chipScroll.addView(chipRow);
        root.addView(chipScroll, new LinearLayout.LayoutParams(MATCH, WRAP));

        info = tv("", 12, th.dim, false);
        info.setPadding(dp(18), dp(6), dp(18), dp(2));
        info.setVisibility(View.GONE);
        root.addView(info, new LinearLayout.LayoutParams(MATCH, WRAP));

        // --- область результатов
        FrameLayout content = new FrameLayout(this);

        adapter = new ProductAdapter();
        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list.setClipToPadding(false);
        list.setPadding(0, dp(4), 0, dp(20));
        list.setAdapter(adapter);
        content.addView(list, new FrameLayout.LayoutParams(MATCH, MATCH));

        stateBox = new LinearLayout(this);
        stateBox.setOrientation(LinearLayout.VERTICAL);
        stateBox.setGravity(Gravity.CENTER_HORIZONTAL);
        stateBox.setPadding(dp(28), dp(16), dp(28), dp(16));

        progress = new ProgressBar(this);
        progress.setIndeterminateTintList(ColorStateList.valueOf(th.accent));
        stateBox.addView(progress, new LinearLayout.LayoutParams(dp(44), dp(44)));

        stateText = tv("", 15, th.dim, false);
        stateText.setGravity(Gravity.CENTER);
        stateText.setLineSpacing(0, 1.15f);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        stLp.topMargin = dp(12);
        stateBox.addView(stateText, stLp);

        openWeb = tv("Открыть поиск на Wildberries", 14, th.onAccent, true);
        openWeb.setGravity(Gravity.CENTER);
        openWeb.setBackground(roundRect(th.accent, 14));
        openWeb.setPadding(dp(18), dp(12), dp(18), dp(12));
        openWeb.setOnClickListener(v -> openSearchOnWeb());
        LinearLayout.LayoutParams owLp = new LinearLayout.LayoutParams(WRAP, WRAP);
        owLp.topMargin = dp(18);
        stateBox.addView(openWeb, owLp);

        content.addView(stateBox, new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER));
        root.addView(content, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        setContentView(root);
        styleChips();
        refreshState();
    }

    private int[] headerColors() {
        if (th.vivid) {
            return new int[]{th.accent, th.accent2};
        }
        return new int[]{blend(th.accent2, th.bg, 0.45f), blend(th.accent2, th.bg, 0.80f)};
    }

    private TextView headerPill(String text) {
        TextView t = tv(text, 13, 0xFFFFFFFF, true);
        t.setBackground(roundRect(0x33FFFFFF, 18));
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        return t;
    }

    private void styleChips() {
        for (int i = 0; i < chips.length; i++) {
            boolean on = i == sortMode;
            chips[i].setTextColor(on ? th.onAccent : th.dim);
            chips[i].setBackground(roundRect(on ? th.accent : th.surface, 20));
        }
    }

    private void refreshState() {
        boolean hasResults = !loading && error == null && !shown.isEmpty();
        list.setVisibility(hasResults ? View.VISIBLE : View.GONE);
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);

        boolean empty = !loading && error == null && pool != null && shown.isEmpty();
        openWeb.setVisibility((error != null || empty) ? View.VISIBLE : View.GONE);

        if (hasResults) {
            stateBox.setVisibility(View.GONE);
            info.setVisibility(View.VISIBLE);
            info.setText("Показано " + shown.size() + " из " + pool.size()
                    + " найденных · " + SORT_LABELS[sortMode].toLowerCase(Locale.ROOT));
            return;
        }
        info.setVisibility(View.GONE);
        stateBox.setVisibility(View.VISIBLE);
        if (loading) {
            stateText.setText("Ищу на Wildberries…");
        } else if (error != null) {
            stateText.setText(error);
        } else if (pool == null) {
            stateText.setText("Введите название товара, например «кроссовки мужские».\n"
                    + "Покажу 30 вариантов с низкой ценой и высоким рейтингом.");
        } else {
            stateText.setText("По запросу «" + query + "» ничего не нашлось.\n"
                    + "Попробуйте другое название.");
        }
    }

    // ---------------------------------------------------------------- поиск

    private void doSearch() {
        final String q = input.getText().toString().trim();
        if (q.isEmpty()) {
            Toast.makeText(this, "Введите название товара", Toast.LENGTH_SHORT).show();
            return;
        }
        hideKeyboard();
        query = q;
        sp.edit().putString("q", q).apply();
        loading = true;
        error = null;
        pool = null;
        shown.clear();
        adapter.notifyDataSetChanged();
        refreshState();

        final int myTicket = ++ticket;
        io.execute(() -> {
            List<Product> result = null;
            String err = null;
            try {
                result = WbApi.search(q);
            } catch (WbApi.ApiException e) {
                err = String.valueOf(e.getMessage());
            } catch (Throwable e) {
                err = String.valueOf(e);
            }
            final List<Product> fr = result;
            final String fe = err;
            runOnUiThread(() -> {
                if (myTicket != ticket || isFinishing()) {
                    return;
                }
                if (fr != null) {
                    deliver(fr, null);
                } else {
                    startWebSearch(q, myTicket, fe);
                }
            });
        });
    }

    /** Прямой запрос не удался (защита от ботов) — ищем через скрытый встроенный браузер. */
    private void startWebSearch(final String q, final int myTicket, final String nativeErr) {
        new WbWebSearch(this, q, (found, webErr) -> {
            if (myTicket != ticket || isFinishing()) {
                return;
            }
            if (found != null) {
                deliver(found, null);
            } else {
                deliver(null, "Не удалось получить данные Wildberries.\n"
                        + "Прямой запрос: " + nativeErr + "\n"
                        + "Через браузер: " + webErr + "\n"
                        + "Откройте поиск прямо на Wildberries.");
            }
        }).start();
    }

    private void deliver(List<Product> result, String err) {
        loading = false;
        error = err;
        pool = result;
        applySort();
        adapter.notifyDataSetChanged();
        list.setSelection(0);
        refreshState();
    }

    private void applySort() {
        shown.clear();
        if (pool != null) {
            shown.addAll(pick(pool, sortMode, LIMIT));
        }
    }

    /**
     * Выбор товаров. Режим 0 «Выгодные» и 1 «Дешевле» — сначала самые дешёвые среди товаров
     * с хорошим рейтингом и достаточным числом отзывов, затем при нехватке — среди менее
     * проверенных. Режим 2 «Рейтинг» — по убыванию рейтинга.
     */
    static List<Product> pick(List<Product> pool, int mode, int limit) {
        List<Product> ok = new ArrayList<>();
        for (Product p : pool) {
            if (p.price > 0 && p.inStock) {
                ok.add(p);
            }
        }
        Comparator<Product> byPrice = (a, b) -> Double.compare(a.price, b.price);
        Comparator<Product> byRating = (a, b) -> {
            int c = Double.compare(b.rating, a.rating);
            if (c != 0) {
                return c;
            }
            c = Integer.compare(b.feedbacks, a.feedbacks);
            if (c != 0) {
                return c;
            }
            return Double.compare(a.price, b.price);
        };
        double[][] tiers;
        if (mode == 0) {
            tiers = new double[][]{{4.7, 30}, {4.5, 15}, {4.0, 5}, {0, 0}};
        } else if (mode == 1) {
            tiers = new double[][]{{4.0, 5}, {0, 0}};
        } else {
            tiers = new double[][]{{0, 10}, {0, 0}};
        }
        List<Product> out = new ArrayList<>();
        Set<Long> used = new HashSet<>();
        for (double[] t : tiers) {
            List<Product> tier = new ArrayList<>();
            for (Product p : ok) {
                if (!used.contains(Long.valueOf(p.id)) && p.rating >= t[0] && p.feedbacks >= t[1]) {
                    tier.add(p);
                }
            }
            Collections.sort(tier, mode == 2 ? byRating : byPrice);
            for (Product p : tier) {
                if (out.size() >= limit) {
                    break;
                }
                out.add(p);
                used.add(Long.valueOf(p.id));
            }
            if (out.size() >= limit) {
                break;
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- переходы на Wildberries

    private void openProduct(Product p) {
        openUrl("https://www.wildberries.ru/catalog/" + p.id + "/detail.aspx");
    }

    private void openSearchOnWeb() {
        openUrl("https://www.wildberries.ru/catalog/0/search.aspx?search=" + Uri.encode(query));
    }

    /** Сначала пробуем приложение Wildberries, если его нет — открываем в браузере. */
    private void openUrl(String url) {
        Uri uri = Uri.parse(url);
        Intent app = new Intent(Intent.ACTION_VIEW, uri);
        app.setPackage(WB_PACKAGE);
        try {
            startActivity(app);
            return;
        } catch (ActivityNotFoundException ignored) {
            // приложения нет — откроем в браузере
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Не удалось открыть ссылку", Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- диалоги выбора темы и шрифта

    private void showThemes() {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = dialogBox("Тёмные темы");
        ScrollView sv = new ScrollView(this);
        LinearLayout lst = new LinearLayout(this);
        lst.setOrientation(LinearLayout.VERTICAL);
        sv.addView(lst);

        for (int i = 0; i < Palette.ALL.length; i++) {
            final int idx = i;
            Palette t = Palette.ALL[i];
            boolean sel = i == themeIdx;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(14), dp(10));
            GradientDrawable rg = roundRect(t.bg, 14);
            rg.setStroke(dp(sel ? 2 : 1), sel ? t.accent : t.surface2);
            row.setBackground(rg);

            View swatch = new View(this);
            GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{t.accent, t.accent2});
            sg.setShape(GradientDrawable.OVAL);
            swatch.setBackground(sg);
            row.addView(swatch, new LinearLayout.LayoutParams(dp(28), dp(28)));

            TextView name = tv(t.name, 15, t.text, true);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            nlp.leftMargin = dp(12);
            row.addView(name, nlp);

            if (sel) {
                row.addView(tv("✓", 16, t.accent, true));
            }
            row.setOnClickListener(v -> {
                themeIdx = idx;
                sp.edit().putInt("theme", idx).apply();
                dlg[0].dismiss();
                buildUi();
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
            rlp.bottomMargin = dp(8);
            lst.addView(row, rlp);
        }
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, dialogHeight()));
        dlg[0] = makeDialog(box);
        dlg[0].show();
    }

    private void showFonts() {
        final AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = dialogBox("Шрифты");
        ScrollView sv = new ScrollView(this);
        LinearLayout lst = new LinearLayout(this);
        lst.setOrientation(LinearLayout.VERTICAL);
        sv.addView(lst);

        for (int i = 0; i < Fonts.ALL.length; i++) {
            final int idx = i;
            Fonts.Def d = Fonts.ALL[i];
            boolean sel = i == fontIdx;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(10), dp(14), dp(12));
            GradientDrawable rg = roundRect(th.surface2, 14);
            rg.setStroke(dp(sel ? 2 : 1), sel ? th.accent : th.surface);
            row.setBackground(rg);

            TextView label = tv((sel ? "✓ " : "") + d.name + " · " + d.desc, 12, th.dim, false);
            row.addView(label);

            TextView sample = new TextView(this);
            sample.setText("Наушники беспроводные — 1 290 ₽  ★ 4,9");
            sample.setTextColor(th.text);
            sample.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            sample.setTypeface(Fonts.regular(this, i));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(WRAP, WRAP);
            slp.topMargin = dp(6);
            row.addView(sample, slp);

            row.setOnClickListener(v -> {
                fontIdx = idx;
                sp.edit().putInt("font", idx).apply();
                dlg[0].dismiss();
                buildUi();
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH, WRAP);
            rlp.bottomMargin = dp(8);
            lst.addView(row, rlp);
        }
        box.addView(sv, new LinearLayout.LayoutParams(MATCH, dialogHeight()));
        dlg[0] = makeDialog(box);
        dlg[0].show();
    }

    private LinearLayout dialogBox(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(12));
        TextView t = tv(title, 18, th.text, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP, WRAP);
        lp.bottomMargin = dp(12);
        box.addView(t, lp);
        return box;
    }

    private AlertDialog makeDialog(LinearLayout box) {
        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(roundRect(th.surface, 22));
        }
        return d;
    }

    private int dialogHeight() {
        return (int) (getResources().getDisplayMetrics().heightPixels * 0.6f);
    }

    // ---------------------------------------------------------------- список товаров

    private final class ProductAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return shown.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Holder h;
            View v = convertView;
            if (v == null) {
                h = new Holder();
                v = h.build();
                v.setTag(h);
            } else {
                h = (Holder) v.getTag();
            }
            h.bind(shown.get(position), position);
            return v;
        }
    }

    private final class Holder {
        LinearLayout card;
        ImageView img;
        TextView badge;
        TextView rank;
        TextView name;
        TextView brand;
        TextView stars;
        TextView reviews;
        TextView price;
        TextView old;
        TextView open;

        View build() {
            FrameLayout outer = new FrameLayout(MainActivity.this);
            outer.setPadding(dp(12), dp(6), dp(12), dp(6));

            card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setBackground(roundRect(th.surface, 18));
            card.setPadding(dp(10), dp(10), dp(12), dp(10));
            outer.addView(card, new FrameLayout.LayoutParams(MATCH, WRAP));

            FrameLayout imgBox = new FrameLayout(MainActivity.this);
            img = new ImageView(MainActivity.this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setBackground(roundRect(th.surface2, 12));
            img.setClipToOutline(true);
            imgBox.addView(img, new FrameLayout.LayoutParams(dp(96), dp(128)));

            badge = tv("", 11, 0xFFFFFFFF, true);
            badge.setBackground(roundRect(0xFFD81B60, 8));
            badge.setPadding(dp(6), dp(3), dp(6), dp(3));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(WRAP, WRAP,
                    Gravity.TOP | Gravity.START);
            bp.setMargins(dp(4), dp(4), 0, 0);
            imgBox.addView(badge, bp);

            rank = tv("", 11, 0xFFFFFFFF, true);
            rank.setBackground(roundRect(0x99000000, 8));
            rank.setPadding(dp(6), dp(3), dp(6), dp(3));
            FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(WRAP, WRAP,
                    Gravity.BOTTOM | Gravity.START);
            rp.setMargins(dp(4), 0, 0, dp(4));
            imgBox.addView(rank, rp);

            card.addView(imgBox, new LinearLayout.LayoutParams(dp(96), dp(128)));

            LinearLayout col = new LinearLayout(MainActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, WRAP, 1f);
            cp.leftMargin = dp(12);
            card.addView(col, cp);

            name = tv("", 14, th.text, false);
            name.setMaxLines(2);
            name.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(name);

            brand = tv("", 12, th.dim, false);
            brand.setMaxLines(1);
            brand.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            brLp.topMargin = dp(4);
            col.addView(brand, brLp);

            LinearLayout ratingRow = new LinearLayout(MainActivity.this);
            ratingRow.setOrientation(LinearLayout.HORIZONTAL);
            ratingRow.setGravity(Gravity.CENTER_VERTICAL);
            stars = tv("", 13, Palette.STAR, true);
            reviews = tv("", 12, th.dim, false);
            ratingRow.addView(stars);
            LinearLayout.LayoutParams rvLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            rvLp.leftMargin = dp(8);
            ratingRow.addView(reviews, rvLp);
            LinearLayout.LayoutParams rrLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            rrLp.topMargin = dp(8);
            col.addView(ratingRow, rrLp);

            LinearLayout priceRow = new LinearLayout(MainActivity.this);
            priceRow.setOrientation(LinearLayout.HORIZONTAL);
            priceRow.setGravity(Gravity.BOTTOM);
            price = tv("", 20, th.price, true);
            old = tv("", 12, th.dim, false);
            old.setPaintFlags(old.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            priceRow.addView(price);
            LinearLayout.LayoutParams oldLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            oldLp.leftMargin = dp(8);
            priceRow.addView(old, oldLp);
            LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            prLp.topMargin = dp(8);
            col.addView(priceRow, prLp);

            open = tv("Открыть на Wildberries  ›", 12, th.accent, true);
            LinearLayout.LayoutParams opLp = new LinearLayout.LayoutParams(WRAP, WRAP);
            opLp.topMargin = dp(10);
            col.addView(open, opLp);

            return outer;
        }

        void bind(final Product p, int pos) {
            name.setText(p.name);

            String b = p.brand;
            if (!p.supplier.isEmpty() && !p.supplier.equalsIgnoreCase(p.brand)) {
                b = b.isEmpty() ? p.supplier : b + " · " + p.supplier;
            }
            brand.setText(b);
            brand.setVisibility(b.isEmpty() ? View.GONE : View.VISIBLE);

            if (p.rating > 0) {
                stars.setText("★ " + String.format(Locale.forLanguageTag("ru"), "%.1f", p.rating));
                stars.setVisibility(View.VISIBLE);
            } else {
                stars.setVisibility(View.GONE);
            }
            reviews.setText(p.feedbacks > 0
                    ? group(p.feedbacks) + " " + plural(p.feedbacks, "отзыв", "отзыва", "отзывов")
                    : "пока нет отзывов");

            price.setText(money(p.price));
            if (p.basicPrice > p.price * 1.01) {
                old.setText(money(p.basicPrice));
                old.setVisibility(View.VISIBLE);
                int disc = (int) Math.round((1 - p.price / p.basicPrice) * 100);
                badge.setText("−" + disc + "%");
                badge.setVisibility(View.VISIBLE);
            } else {
                old.setVisibility(View.GONE);
                badge.setVisibility(View.GONE);
            }
            rank.setText("#" + (pos + 1));
            ImageLoader.load(img, p.id);
            card.setOnClickListener(v -> openProduct(p));
        }
    }

    // ---------------------------------------------------------------- вспомогательное

    private TextView tv(String text, float sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setTypeface(bold ? tfb : tf);
        v.setIncludeFontPadding(false);
        return v;
    }

    private GradientDrawable roundRect(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * dens);
        return g;
    }

    private int dp(int v) {
        return (int) (v * dens + 0.5f);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && input != null) {
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
            input.clearFocus();
        }
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int blend(int a, int b, float t) {
        int r = (int) (Color.red(a) * (1 - t) + Color.red(b) * t);
        int g = (int) (Color.green(a) * (1 - t) + Color.green(b) * t);
        int bl = (int) (Color.blue(a) * (1 - t) + Color.blue(b) * t);
        return Color.rgb(r, g, bl);
    }

    /** 12345 -> «12 345» (с неразрывными пробелами). */
    static String group(long n) {
        String s = Long.toString(n);
        StringBuilder sb = new StringBuilder();
        int cnt = 0;
        for (int i = s.length() - 1; i >= 0; i--) {
            sb.append(s.charAt(i));
            cnt++;
            if (cnt % 3 == 0 && i > 0) {
                sb.append(' ');
            }
        }
        return sb.reverse().toString();
    }

    static String money(double v) {
        return group(Math.round(v)) + " ₽";
    }

    static String plural(int n, String one, String few, String many) {
        int n10 = n % 10;
        int n100 = n % 100;
        if (n10 == 1 && n100 != 11) {
            return one;
        }
        if (n10 >= 2 && n10 <= 4 && (n100 < 12 || n100 > 14)) {
            return few;
        }
        return many;
    }
}
