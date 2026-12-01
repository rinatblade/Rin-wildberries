package com.rin.wildberries;

/** Тёмная цветовая тема приложения. */
final class Palette {
    final String name;
    final int bg, surface, surface2, accent, accent2, text, dim, price, onAccent;
    final boolean vivid;

    static final int STAR = 0xFFFFC93C;
    private static final int DARK = 0xFF10141A;
    private static final int WHITE = 0xFFFFFFFF;

    Palette(String name, int bg, int surface, int surface2, int accent, int accent2,
            int text, int dim, int price, int onAccent, boolean vivid) {
        this.name = name;
        this.bg = bg;
        this.surface = surface;
        this.surface2 = surface2;
        this.accent = accent;
        this.accent2 = accent2;
        this.text = text;
        this.dim = dim;
        this.price = price;
        this.onAccent = onAccent;
        this.vivid = vivid;
    }

    /** 15 тёмных тем: первая — в стиле Wildberries, остальные строгие. */
    static final Palette[] ALL = {
            new Palette("Wildberries", 0xFF17061F, 0xFF251033, 0xFF311545, 0xFFCB11AB, 0xFF6A1B9A,
                    0xFFFFFFFF, 0xFFC0A9D3, 0xFFFF6FE5, WHITE, true),
            new Palette("Графит", 0xFF121212, 0xFF1E1E1E, 0xFF2A2A2A, 0xFFB0BEC5, 0xFF607D8B,
                    0xFFECEFF1, 0xFF90A4AE, 0xFFFFFFFF, DARK, false),
            new Palette("Полночь", 0xFF0B1020, 0xFF141B33, 0xFF1C2545, 0xFF5C7CFA, 0xFF3B4CCA,
                    0xFFE8ECFF, 0xFF8B96C2, 0xFF8FA8FF, DARK, false),
            new Palette("Золото", 0xFF0F0E0A, 0xFF1B1913, 0xFF26231A, 0xFFD4AF37, 0xFF8C6D1F,
                    0xFFF5F0DC, 0xFFA59D80, 0xFFE6C65A, DARK, false),
            new Palette("Океан", 0xFF07161C, 0xFF0E2530, 0xFF14323F, 0xFF26A6C4, 0xFF0E6E86,
                    0xFFE3F6FB, 0xFF7FAAB8, 0xFF4DD0E8, DARK, false),
            new Palette("Хвоя", 0xFF0A1510, 0xFF12241A, 0xFF1A3325, 0xFF3DB26B, 0xFF1E7A45,
                    0xFFE6F5EC, 0xFF7FA891, 0xFF5BD58A, DARK, false),
            new Palette("Бордо", 0xFF170A0E, 0xFF26121A, 0xFF341A24, 0xFFC2185B, 0xFF7B1038,
                    0xFFFBE8EE, 0xFFB88C99, 0xFFFF6B9A, WHITE, false),
            new Palette("Индиго", 0xFF0E0B1E, 0xFF181332, 0xFF231C47, 0xFF7C4DFF, 0xFF4527A0,
                    0xFFECE8FF, 0xFF9A91C9, 0xFFA58BFF, WHITE, false),
            new Palette("Сланец", 0xFF10151A, 0xFF1A222A, 0xFF232E38, 0xFF78909C, 0xFF455A64,
                    0xFFE4EAEE, 0xFF8697A3, 0xFFA9BCC7, DARK, false),
            new Palette("Эспрессо", 0xFF140E0A, 0xFF231913, 0xFF30231B, 0xFFC98F5E, 0xFF8A5A33,
                    0xFFF3E9E0, 0xFFA8927F, 0xFFE0A877, DARK, false),
            new Palette("Обсидиан", 0xFF000000, 0xFF0E0E0E, 0xFF1A1A1A, 0xFFF2F2F2, 0xFF8E8E8E,
                    0xFFFFFFFF, 0xFF8A8A8A, 0xFFFFFFFF, DARK, false),
            new Palette("Сталь", 0xFF0D1318, 0xFF172029, 0xFF212D38, 0xFF4FA3D9, 0xFF2B6C99,
                    0xFFE6EEF4, 0xFF86A0B3, 0xFF7CC0EE, DARK, false),
            new Palette("Мох", 0xFF11140C, 0xFF1C2114, 0xFF272E1C, 0xFF8DB33A, 0xFF587321,
                    0xFFEEF3DF, 0xFF98A47E, 0xFFB4D95C, DARK, false),
            new Palette("Лаванда", 0xFF130F1A, 0xFF201929, 0xFF2C2338, 0xFFB388EB, 0xFF7E57A8,
                    0xFFF1E9FA, 0xFFA595BA, 0xFFC8A6F2, DARK, false),
            new Palette("Медь", 0xFF160D09, 0xFF25150E, 0xFF331E14, 0xFFE0703A, 0xFFA0431A,
                    0xFFFBEBE1, 0xFFB58F7C, 0xFFFF9560, DARK, false),
    };
}
