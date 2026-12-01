package com.rin.wildberries;

import android.content.Context;
import android.graphics.Typeface;

/** 20 шрифтов с полной поддержкой кириллицы, лежат в assets/fonts. */
final class Fonts {

    static final class Def {
        final String name;
        final String desc;
        final String file;
        final boolean variable;

        Def(String name, String desc, String file, boolean variable) {
            this.name = name;
            this.desc = desc;
            this.file = file;
            this.variable = variable;
        }
    }

    static final Def[] ALL = {
            new Def("Roboto", "нейтральный", "roboto.ttf", true),
            new Def("Open Sans", "мягкий", "open_sans.ttf", true),
            new Def("Montserrat", "геометрический", "montserrat.ttf", true),
            new Def("Fira Sans", "технический", "fira_sans.ttf", false),
            new Def("Fira Sans Light", "тонкий", "fira_light.ttf", false),
            new Def("Inter", "интерфейсный", "inter.otf", false),
            new Def("Inter Display", "заголовочный", "inter_display.otf", false),
            new Def("Source Sans 3", "строгий", "source_sans.ttf", true),
            new Def("Carlito", "офисный", "carlito.ttf", false),
            new Def("Liberation Sans", "классический", "liberation_sans.ttf", false),
            new Def("Liberation Narrow", "узкий", "liberation_narrow.ttf", false),
            new Def("Liberation Serif", "с засечками", "liberation_serif.ttf", false),
            new Def("Liberation Mono", "моноширинный", "liberation_mono.ttf", false),
            new Def("Lora", "книжный", "lora.ttf", true),
            new Def("Bitter", "плакатный", "bitter.ttf", true),
            new Def("DejaVu Sans", "широкий", "dejavu_sans.ttf", false),
            new Def("DejaVu Serif", "крупные засечки", "dejavu_serif.ttf", false),
            new Def("DejaVu Mono", "кодовый", "dejavu_mono.ttf", false),
            new Def("Anonymous Pro", "печатная машинка", "anonymous_pro.ttf", false),
            new Def("Comic Relief", "дружелюбный", "comic_relief.ttf", false),
    };

    private static final Typeface[] REGULAR = new Typeface[ALL.length];
    private static final Typeface[] BOLD = new Typeface[ALL.length];

    static Typeface regular(Context c, int i) {
        if (REGULAR[i] == null) {
            REGULAR[i] = build(c, ALL[i], 400);
        }
        return REGULAR[i];
    }

    static Typeface bold(Context c, int i) {
        if (BOLD[i] == null) {
            Typeface t = null;
            if (ALL[i].variable) {
                t = build(c, ALL[i], 700);
            }
            if (t == null) {
                t = Typeface.create(regular(c, i), Typeface.BOLD);
            }
            BOLD[i] = t;
        }
        return BOLD[i];
    }

    private static Typeface build(Context c, Def d, int weight) {
        try {
            Typeface.Builder b = new Typeface.Builder(c.getAssets(), "fonts/" + d.file);
            if (d.variable) {
                // у вариативных шрифтов вес по умолчанию бывает «тонкий», задаём явно
                b.setFontVariationSettings("'wght' " + weight);
            }
            Typeface t = b.build();
            if (t != null) {
                return t;
            }
        } catch (Throwable ignored) {
            // пробуем запасной путь ниже
        }
        try {
            return Typeface.createFromAsset(c.getAssets(), "fonts/" + d.file);
        } catch (Throwable e) {
            return Typeface.DEFAULT;
        }
    }
}
