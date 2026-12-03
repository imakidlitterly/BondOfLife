package dev.unbound.bondoflife;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

final class FakeHearts {
    static final Key FONT = Key.key("bondoflife", "hud");
    private static final char LOCKED = '';
    private static final char LOCKED_HALF = '';
    private static final int[] BITS = new int[]{64, 32, 16, 8, 4, 2, 1};
    private static final int HEART_STEP = 8;
    private static final int GLYPH_ADVANCE = 10;
    private static final int SLOTS = 10;
    private static final int ROW_LEFT = 91;

    private FakeHearts() {
    }

    static Component render(double locked) {
        StringBuilder sb = new StringBuilder();
        shift(sb, -ROW_LEFT);
        int used = 0;
        for (int i = 0; i < SLOTS; ++i) {
            double overlap = Math.min(1.0, Math.max(0.0, (double) (i + 1) - (SLOTS - locked)));
            if (overlap >= 0.99) {
                sb.append(LOCKED);
                shift(sb, HEART_STEP - GLYPH_ADVANCE);
            } else if (overlap >= 0.49) {
                sb.append(LOCKED_HALF);
                shift(sb, HEART_STEP - GLYPH_ADVANCE);
            } else {
                shift(sb, HEART_STEP);
            }
            used += HEART_STEP;
        }
        shift(sb, ROW_LEFT - used);
        return Component.text(sb.toString()).font(FONT);
    }

    private static void shift(StringBuilder sb, int amount) {
        int base = amount < 0 ? 63488 : 63744;
        int n = Math.abs(amount);
        for (int bit : BITS) {
            while (n >= bit) {
                sb.append((char) (base + bit));
                n -= bit;
            }
        }
    }
}
