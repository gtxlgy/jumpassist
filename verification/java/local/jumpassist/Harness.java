package local.jumpassist;

import java.util.Locale;

/** 合成画面对照测试：把与 Rust `testkit` 完全相同的画面喂给原版 Java 实现。 */
public final class Harness {
    static final double SLOPE = 1.0 / Math.sqrt(3.0);
    static final int W = 414, H = 736;
    static final int[] PX = new int[W * H];
    static final int PAWN_COLOR = 0x3c4166;
    static final int WARM_FACE = 0xd9d2c4;
    static final int COOL_FACE = 0xcfc7b8;

    public static void main(String[] args) {
        standard();
        standardWithBonus();
        roundPlatform();
    }

    static void standard() {
        wallpaper();
        rhombus(207, 430, 120, WARM_FACE);
        rhombus(327, 322, 60, COOL_FACE);
        pawn(207, 318);
        report("standard");
    }

    static void standardWithBonus() {
        wallpaper();
        rhombus(207, 430, 120, WARM_FACE);
        rhombus(327, 322, 60, COOL_FACE);
        paintBonus(BonusPlatform.WECHAT_PAY, 327, 322, 60, 100);
        pawn(207, 318);
        report("bonus");
    }

    static void roundPlatform() {
        wallpaper();
        rhombus(150, 460, 130, WARM_FACE);
        ellipse(300, 316, 52.0, COOL_FACE);
        pawn(150, 330);
        report("round");
    }

    static void report(String name) {
        BoardDetector.Detection detection = new BoardDetector().detect(PX, W, H);
        if (detection == null) {
            System.out.println(name + " ok=0");
            return;
        }
        double distance = detection.distance();
        int duration = new JumpModel(60).duration(distance, 0);
        System.out.println(String.format(Locale.ROOT,
                "%s ok=1 start=%.4f,%.4f goal=%.4f,%.4f scale=%.6f sig=%d bonus=%s distance=%.4f duration=%d",
                name, detection.startX, detection.startY, detection.goalX, detection.goalY,
                detection.scale, detection.scoreSignature,
                detection.bonus == null ? "none" : detection.bonus.name(),
                distance, duration));
    }

    static void wallpaper() {
        for (int y = 0; y < H; y++) {
            int r = 240 - y * 12 / H, g = 242 - y * 12 / H, b = 236 - y * 10 / H;
            int color = (r << 16) | (g << 8) | b;
            for (int x = 0; x < W; x++) PX[y * W + x] = color;
        }
    }

    static void rhombus(int cx, int cy, int radius, int color) {
        int halfHeight = (int) Math.round(SLOPE * radius);
        for (int y = cy - halfHeight; y <= cy + halfHeight; y++) {
            double dy = Math.abs(y - cy);
            double half = radius - dy / SLOPE;
            int x0 = (int) Math.round(cx - half), x1 = (int) Math.round(cx + half);
            for (int x = x0; x <= x1; x++) set(x, y, color);
        }
    }

    static void ellipse(int cx, int cy, double rx, int color) {
        double ry = rx * SLOPE;
        int limitY = (int) Math.ceil(ry), limitX = (int) Math.ceil(rx);
        for (int y = cy - limitY; y <= cy + limitY; y++) {
            for (int x = cx - limitX; x <= cx + limitX; x++) {
                double dx = (x - cx) / rx, dy = (y - cy) / ry;
                if (dx * dx + dy * dy <= 1.0) set(x, y, color);
            }
        }
    }

    static void disc(int cx, int cy, double radius, int color) {
        int limit = (int) Math.ceil(radius);
        for (int y = cy - limit; y <= cy + limit; y++) {
            for (int x = cx - limit; x <= cx + limit; x++) {
                double dx = x - cx, dy = y - cy;
                if (dx * dx + dy * dy <= radius * radius) set(x, y, color);
            }
        }
    }

    static void rect(int x0, int y0, int x1, int y1, int color) {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) set(x, y, color);
    }

    static void pawn(int cx, int headTop) {
        disc(cx, (int) Math.round(headTop + 11.5), 11.5, PAWN_COLOR);
        rect(cx - 12, headTop + 26, cx + 12, headTop + 72, PAWN_COLOR);
        rect(cx - 14, headTop + 69, cx + 14, headTop + 72, PAWN_COLOR);
    }

    static void paintBonus(BonusPlatform bonus, int cx, int cy, int radius, int scale) {
        int[] samples = bonus.samples();
        double unit = radius * scale / 10000.0;
        for (int i = 0; i < samples.length; i += 3) {
            int px = cx + (int) Math.round(samples[i] * unit);
            int py = cy + (int) Math.round(samples[i + 1] * unit);
            rect(px - 1, py - 1, px + 1, py + 1, samples[i + 2]);
        }
    }

    static void set(int x, int y, int color) {
        if (x >= 0 && y >= 0 && x < W && y < H) PX[y * W + x] = color;
    }
}
