package local.jumpassist;

/** Fits the exposed back edge of a square or circular platform in the game's projection. */
final class PlatformContour {
    private static final double SLOPE = JumpModel.FLOOR_SLOPE;
    private static final int AXIS_TOLERANCE = 24;
    private static final int MIN_RADIUS = 22;
    private static final int MAX_RADIUS = 103;
    private static final int EDGE_TOLERANCE = 3;
    private static final int SAMPLES_PER_SIDE = 8;

    static Face find(int[] pixels, boolean[] mask, int width, int first, double pawnX, double footY) {
        // Read each column independently. The front of the target may be connected to the
        // current platform, but both sides of its upper contour can still be visible.
        int last = (int) footY - 7;
        byte[] edges = new byte[last * width];
        for (int x = 1; x < width - 1; x++) {
            for (int y = first + 3; y < last - 3; y++) {
                int index = y * width + x;
                if (!mask[index] || !mask[index + width] || !mask[index + 2 * width]
                        || mask[index - width] || mask[index - 2 * width]) continue;
                for (int offset = -EDGE_TOLERANCE; offset <= EDGE_TOLERANCE; offset++) {
                    int edge = index + offset * width;
                    edges[edge] = (byte) Math.max(edges[edge], EDGE_TOLERANCE + 1 - Math.abs(offset));
                }
            }
        }
        Face best = null;
        for (int radius = 13; radius <= MAX_RADIUS; radius += 3) {
            for (boolean round : new boolean[] {false, true}) {
                if (!round && radius < MIN_RADIUS) continue;
                Shape shape = new Shape(radius, round);
                for (int x = radius + 2; x < width - radius - 2; x += 2) {
                    double dx = Math.abs(x - pawnX);
                    if (dx < 27) continue;
                    double axisY = footY - SLOPE * dx;
                    int top = Math.max(first + shape.height, (int) axisY - AXIS_TOLERANCE);
                    int bottom = Math.min(last - 1, (int) axisY + AXIS_TOLERANCE);
                    for (int y = top; y <= bottom; y += 2) {
                        best = candidate(best, pixels, mask, edges, width, shape, x, y, pawnX, footY);
                    }
                }
            }
        }
        if (best == null) return null;

        Face coarse = best;
        for (int radius = coarse.shape.radius - 2; radius <= coarse.shape.radius + 2; radius++) {
            Shape shape = new Shape(radius, coarse.shape.round);
            for (int x = coarse.x - 2; x <= coarse.x + 2; x++) {
                if (x - radius < 2 || x + radius >= width - 2) continue;
                for (int y = coarse.y - 2; y <= coarse.y + 2; y++) {
                    if (y - shape.height < first || y >= last) continue;
                    best = candidate(best, pixels, mask, edges, width, shape, x, y, pawnX, footY);
                }
            }
        }
        return best;
    }

    private static Face candidate(Face best, int[] pixels, boolean[] mask, byte[] edges, int width, Shape shape,
                                  int x, int y, double pawnX, double footY) {
        double dx = Math.abs(x - pawnX);
        if (dx < 27 || shape.contains(dx, footY - y, 12)) return best;
        int middle = y * width + x;
        if (!mask[middle] || !mask[middle - 6] || !mask[middle + 6]) return best;

        int left = 0, right = 0, strength = 0;
        for (int sample = 0; sample < SAMPLES_PER_SIDE; sample++) {
            int index = middle - shape.rise[sample] * width;
            int a = edges[index - shape.offset[sample]];
            int b = edges[index + shape.offset[sample]];
            if (a != 0) left++;
            if (b != 0) right++;
            strength += a + b;
        }
        boolean narrow = shape.radius < MIN_RADIUS;
        if (left < 5 || right < 5 || left + right < (narrow ? 11 : 13)) return best;
        if (narrow && !narrowCap(mask, width, x, y, shape.radius)) return best;
        double axisError = Math.abs(y - (footY - SLOPE * dx));
        double score = strength + (left + right) * 1.5 - axisError * .12;
        if (!shape.round) {
            score += shoulder(edges, width, shape.radius, x, y, -1);
            score += shoulder(edges, width, shape.radius, x, y, 1);
        }
        if (best != null && score <= best.score) return best;
        if (dx < shape.radius + 24 && sameSurface(pixels, width, x, y, pawnX, footY)) return best;
        return new Face(x, y, shape, score);
    }

    private static boolean narrowCap(boolean[] mask, int width, int x, int y, int radius) {
        // A tiny cap has visible left and right boundaries, and a column or stem below.
        int middle = y * width + x;
        return x - radius >= 5 && x + radius + 5 < width
                && mask[middle - radius + 3] && mask[middle + radius - 3]
                && !mask[middle - radius - 5] && !mask[middle + radius + 5]
                && mask[middle + 21 * width];
    }

    private static boolean sameSurface(int[] pixels, int width, int x, int y, double pawnX, double footY) {
        // Reject a partial contour of the pawn's own platform when there is no visible
        // boundary along the path from its foot to the candidate.
        int faceColor = pixels[(y + 6) * width + x];
        double length = Math.hypot(x - pawnX, y - footY);
        int boundarySamples = 0;
        for (int d = 21; d < length - 7; d += 2) {
            double fraction = d / length;
            int px = (int) Math.round(pawnX + fraction * (x - pawnX));
            int py = (int) Math.round(footY + fraction * (y - footY));
            if (BoardDetector.colorDistance(pixels[py * width + px], faceColor) > 15 && ++boundarySamples > 1) {
                return false;
            }
        }
        return true;
    }

    private static int shoulder(byte[] edges, int width, int radius, int x, int y, int side) {
        // A square's two slopes give its apex, but only their endpoints give its width.
        int present = 0, continued = 0;
        for (int offset = -5; offset <= 9; offset++) {
            if (offset == 0 || Math.abs(offset) < 2) continue;
            int px = x + side * (radius + offset);
            int py = y + (int) Math.round(SLOPE * offset);
            if (px < 1 || px >= width - 1 || py * width >= edges.length) continue;
            if (edges[py * width + px] < 2) continue;
            if (offset < 0) present++;
            else if (offset >= 3) continued++;
        }
        return present * 2 - continued * 2;
    }

    private static final class Shape {
        final int radius;
        final boolean round;
        final int height;
        final int[] offset = new int[SAMPLES_PER_SIDE];
        final int[] rise = new int[SAMPLES_PER_SIDE];

        Shape(int radius, boolean round) {
            this.radius = radius;
            this.round = round;
            height = (int) Math.round(SLOPE * radius);
            for (int sample = 0; sample < SAMPLES_PER_SIDE; sample++) {
                offset[sample] = (int) Math.round(radius * (.10 + sample * .115));
                rise[sample] = (int) Math.round(SLOPE * depth(offset[sample], radius));
            }
        }

        boolean contains(double x, double y, int margin) {
            double halfWidth = radius + margin;
            return x <= halfWidth && Math.abs(y) <= SLOPE * depth(x, halfWidth);
        }

        private double depth(double x, double halfWidth) {
            return round ? Math.sqrt(halfWidth * halfWidth - x * x) : halfWidth - x;
        }
    }

    static final class Face {
        final int x, y;
        final Shape shape;
        final double score;

        Face(int x, int y, Shape shape, double score) {
            this.x = x;
            this.y = y;
            this.shape = shape;
            this.score = score;
        }

        int radius() { return shape.radius; }
        boolean isRound() { return shape.round; }
    }
}
