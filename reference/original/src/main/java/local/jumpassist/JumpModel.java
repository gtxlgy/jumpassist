package local.jumpassist;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The package's touchEndAnim and checkHit2Core, evaluated at integer milliseconds. */
final class JumpModel {
    static final double SCREEN_WORLD_WIDTH = 60.0 * 414.0 / 736.0;
    static final double FLOOR_SLOPE = 1.0 / Math.sqrt(3.0);
    static final double MIN_DISTANCE = 4.0;
    private final double[] distances = new double[3001];

    JumpModel(int framesPerSecond) {
        for (int ms = 0; ms < distances.length; ms++) {
            int compressionFrames = Math.min(99, ms * framesPerSecond / 1000);
            distances[ms] = distance(ms, compressionFrames);
        }
    }

    static double worldDistance(double dx, double dy, double canvasWidth) {
        return Math.hypot(dx, dy / FLOOR_SLOPE) * SCREEN_WORLD_WIDTH / canvasWidth;
    }

    static double distance(int milliseconds, int compressionFrames) {
        double t = milliseconds / 1000.0;
        double horizontal = round2(Math.min(70 * t, 150));
        double vertical = round2(Math.min(135 + 15 * t, 180));
        double startY = round2(2.75 - compressionFrames * 0.033875);
        double heightDifference = 2.75 - startY;
        double earlyTime = round2((-vertical
                + Math.sqrt(vertical * vertical - 1440 * heightDifference)) / -720);
        return horizontal * round2(vertical / 720 * 2 - earlyTime);
    }

    int duration(double worldDistance, int offsetMs) {
        if (!Double.isFinite(worldDistance) || worldDistance < MIN_DISTANCE
                || worldDistance > distances[distances.length - 1]) {
            return -1;
        }
        int best = 100;
        double bestError = Double.POSITIVE_INFINITY;
        for (int ms = best; ms < distances.length; ms++) {
            double error = Math.abs(distances[ms] - worldDistance);
            if (error < bestError) {
                bestError = error;
                best = ms;
            }
        }
        return Math.max(85, Math.min(3200, best + offsetMs));
    }

    private static double round2(double value) {
        // toFixed rounds the underlying binary double, including values such as 0.375.
        return new BigDecimal(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
