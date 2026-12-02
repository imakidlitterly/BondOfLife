package dev.unbound.bondoflife;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

final class FakeHearts {
    static final Key FONT = Key.key("bondoflife", "hud");

    private static final char LOCKED = '\ue000';
    private static final char LOCKED_HALF = '\ue001';
    private static final int[] BITS = {64, 32, 16, 8, 4, 2, 1};
    private static final int HEART_STEP = 8;
    private static final int SLOTS = 10;
    private static final int ROW_LEFT = 91;

    private FakeHearts() {}

    static Component render(double locked) {
        StringBuilder sb = new StringBuilder();
        shift(sb, -ROW_LEFT);
        int used = 0;
        for (int i = 0; i < SLOTS; i++) {
            double overlap = Math.min(1.0, Math.max(0.0, (i + 1) - (SLOTS - locked)));
            if (overlap >= 0.99) {
                sb.append(LOCKED);
                shift(sb, -2);
            } else if (overlap >= 0.49) {
                sb.append(LOCKED_HALF);
                shift(sb, -2);
            } else {
                shift(sb, HEART_STEP);
            }
            used += HEART_STEP;
        }
        shift(sb, ROW_LEFT - used);
        return Component.text(sb.toString()).font(FONT);
    }

    private static void shift(StringBuilder sb, int amount) {
        char base = amount < 0 ? (char) 0xF800 : (char) 0xF900;
        int n = Math.abs(amount);
        for (int bit : BITS) {
            while (n >= bit) {
                sb.append((char) (base + bit));
                n -= bit;
            }
        }
    }
}
