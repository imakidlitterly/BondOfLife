package dev.unbound.bondoflife;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;

final class FakeHearts {
    static final Key FONT = Key.key("bondoflife", "hud");

    private static final char FULL = '\ue000';
    private static final char HALF = '\ue001';
    private static final char EMPTY = '\ue002';
    private static final int[] BITS = {64, 32, 16, 8, 4, 2, 1};
    private static final int HEART_STEP = 8;
    private static final int ROW_WIDTH = 182;
    private static final int MAX_SLOTS = 10;

    private FakeHearts() {}

    static int slots(double total) {
        return (int) Math.min(MAX_SLOTS, Math.ceil(total - 1e-9));
    }

    static Component render(double hearts, double total) {
        int slots = slots(total);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < slots; i++) {
            double fill = hearts - i;
            sb.append(fill >= 0.99 ? FULL : fill >= 0.49 ? HALF : EMPTY);
            shift(sb, -2);
        }
        shift(sb, ROW_WIDTH - slots * HEART_STEP);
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
