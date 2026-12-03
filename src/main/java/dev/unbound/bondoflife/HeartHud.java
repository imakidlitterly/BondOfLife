package dev.unbound.bondoflife;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;

final class HeartHud {
    static final Key FONT = Key.key("bondoflife", "hud");
    private static final int[] BITS = new int[]{64, 32, 16, 8, 4, 2, 1};
    private static final int HEART_STEP = 8;
    private static final int GLYPH_ADVANCE = 10;
    private static final int PER_ROW = 10;
    private static final int MAX_ROWS = 3;
    private static final int ROW_LEFT = 91;
    private static final int BASE = 0xE100;
    private static final int ROW_STRIDE = 0x20;
    private static final int ABSORB_FULL = 16;
    private static final int ABSORB_HALF = 17;

    private HeartHud() {
    }

    static Component render(int maxHp, int hp, int absorb, int lockedHp) {
        int containers = (maxHp + 1) / 2;
        int absorbSlots = (absorb + 1) / 2;
        int total = Math.min(containers + absorbSlots, PER_ROW * MAX_ROWS);
        if (total <= 0) {
            return Component.text("");
        }
        int bondStart = Math.max(0, maxHp - lockedHp);
        int rows = (total + PER_ROW - 1) / PER_ROW;
        StringBuilder sb = new StringBuilder();
        shift(sb, -ROW_LEFT);
        for (int r = 0; r < rows; ++r) {
            int count = Math.min(PER_ROW, total - r * PER_ROW);
            for (int c = 0; c < count; ++c) {
                int slot = r * PER_ROW + c;
                int idx;
                if (slot < containers) {
                    int a = half(2 * slot, hp, maxHp, bondStart);
                    int b = half(2 * slot + 1, hp, maxHp, bondStart);
                    idx = a * 4 + b;
                } else {
                    int ai = slot - containers;
                    idx = 2 * ai + 1 < absorb ? ABSORB_FULL : ABSORB_HALF;
                }
                sb.append((char) (BASE + r * ROW_STRIDE + idx));
                shift(sb, HEART_STEP - GLYPH_ADVANCE);
            }
            shift(sb, -HEART_STEP * count);
        }
        shift(sb, ROW_LEFT);
        return Component.text(sb.toString()).font(FONT).shadowColor(ShadowColor.none());
    }

    private static int half(int k, int hp, int maxHp, int bondStart) {
        if (k >= maxHp) {
            return 0;
        }
        boolean filled = k < hp;
        boolean bonded = k >= bondStart;
        if (bonded) {
            return filled ? 3 : 2;
        }
        return filled ? 1 : 0;
    }

    static void shift(StringBuilder sb, int amount) {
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
