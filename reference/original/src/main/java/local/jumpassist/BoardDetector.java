package local.jumpassist;

import java.util.ArrayList;
import java.util.List;

/** Detects the stock pawn and the top face of the next block in a portrait frame. */
final class BoardDetector {
    static final int FRAME_WIDTH = 414;

    static final class Detection {
        final int width;
        final int height;
        final double startX;
        final double startY;
        final double goalX;
        final double goalY;
        final int scoreSignature;
        final double scale;
        final BonusPlatform bonus;

        Detection(int width, int height, double startX, double startY, double goalX, double goalY,
                  int scoreSignature, double scale, BonusPlatform bonus) {
            this.width = width;
            this.height = height;
            this.startX = startX;
            this.startY = startY;
            this.goalX = goalX;
            this.goalY = goalY;
            this.scoreSignature = scoreSignature;
            this.scale = scale;
            this.bonus = bonus;
        }

        double distance() {
            return JumpModel.worldDistance(goalX - startX, goalY - startY, width) / scale;
        }

        boolean agreesWith(Detection other, double tolerance) {
            return other != null && width == other.width && height == other.height
                    && Math.hypot(startX - other.startX, startY - other.startY) <= tolerance
                    && Math.hypot(goalX - other.goalX, goalY - other.goalY) <= tolerance;
        }

        boolean repeats(Detection other) {
            return agreesWith(other, 6.0) && scoreSignature == other.scoreSignature;
        }
    }

    Detection detect(int[] pixels, int width, int height) {
        if (width != FRAME_WIDTH || height < width * 1.35 || height > width * 3
                || pixels.length != width * height) return null;
        int first = (int) (height * .24);
        int last = (int) (height * .79);
        boolean[] pawnMask = new boolean[pixels.length];
        boolean[] objectMask = new boolean[pixels.length];
        int validBackgroundRows = 0;
        int backgroundRows = (int) (height * .36) - first;
        int previousBackground = -1;
        int[] samples = new int[23];
        for (int y = first; y < last; y++) {
            int offset = y * width;
            for (int i = 0; i < samples.length; i++) {
                samples[i] = pixels[offset + (2 * i + 1) * width / (2 * samples.length)] & 0xffffff;
            }
            int background = rowBackground(samples, previousBackground);
            if (background >= 0) {
                previousBackground = background;
                if (y < first + backgroundRows) validBackgroundRows++;
            }
            if (previousBackground < 0) continue;
            for (int x = 1; x < width - 1; x++) {
                int pixel = pixels[offset + x];
                pawnMask[offset + x] = isPawn(pixel);
                objectMask[offset + x] = foreground(pixel, previousBackground);
            }
        }
        if (validBackgroundRows < backgroundRows * .75) return null;

        Pawn pawn = findPawn(pawnMask, objectMask, width, height, first, last);
        if (pawn == null) return null;
        PlatformContour.Face face = PlatformContour.find(pixels, objectMask, width, first, pawn.x, pawn.footY);
        return face == null ? null : new Detection(width, height, pawn.x, pawn.footY, face.x, face.y,
                scoreSignature(pixels, width, height), pawn.scale,
                face.isRound() ? null : BonusPlatform.match(pixels, width, face.x, face.y, face.radius()));
    }

    private static int scoreSignature(int[] pixels, int width, int height) {
        // A successful jump changes the score even if the camera puts the next two
        // platforms in almost exactly the same screen positions.
        int signature = 1;
        for (int y = height / 9; y < height / 4; y += 4) {
            for (int x = width / 14; x < width / 2; x += 4) {
                int pixel = pixels[y * width + x];
                signature = 31 * signature + (red(pixel) < 125 && green(pixel) < 125 && blue(pixel) < 125 ? 1 : 0);
            }
        }
        return signature;
    }
    private static int rowBackground(int[] samples, int previous) {
        int best = -1;
        int votes = 0;
        for (int candidate : samples) {
            if (red(candidate) < 144 || green(candidate) < 150 || blue(candidate) < 128
                    || (previous >= 0 && colorDistance(previous, candidate) > 8)) continue;
            int matches = 0;
            for (int value : samples) {
                if (colorDistance(candidate, value) <= 5) matches++;
            }
            if (matches > votes) {
                votes = matches;
                best = candidate;
            }
        }
        return votes >= 6 ? best : -1;
    }

    private static boolean isPawn(int pixel) {
        int r = red(pixel), g = green(pixel), b = blue(pixel);
        return r >= 30 && r <= 113 && g >= 29 && g <= 112 && b >= 51 && b <= 159
                && b - g >= 6 && b - r >= 6 && Math.abs(r - g) <= 31;
    }

    private static boolean foreground(int pixel, int background) {
        if (colorDistance(pixel, background) < 7) return false;
        double ratio = (double) (red(pixel) + green(pixel) + blue(pixel))
                / (red(background) + green(background) + blue(background));
        if (ratio >= .97) return true;
        // Projected shadows multiply the background color without changing its chromaticity.
        return Math.abs(red(pixel) - ratio * red(background)) > 2.6
                || Math.abs(green(pixel) - ratio * green(background)) > 2.6
                || Math.abs(blue(pixel) - ratio * blue(background)) > 2.6;
    }

    private static Pawn findPawn(boolean[] mask, boolean[] surface, int width, int height, int first, int last) {
        Pawn best = null;
        for (Component head : components(mask, width, first, last, 1)) {
            if (head.width() < 15 || head.width() > 29 || head.height() < 14 || head.height() > 29
                    || head.size < 180 || head.left < 17 || head.right > width - 18) continue;
            double x = (head.left + head.right + 1) * .5;
            // Sphere radius .945 and sphere-center height 6.075, projected by the game camera.
            double diameter = (head.width() + head.height()) * .5;
            double scale = diameter >= 25 ? diameter / 23.0 : 1.0;
            double footY = (head.top + .25) + (6.075 * Math.sqrt(2.0 / 3.0) + .945)
                    * width / JumpModel.SCREEN_WORLD_WIDTH * scale;
            if (footY > last - 24 || footY < height * .38) continue;
            int bodyRows = 0;
            int leftSupport = 0, rightSupport = 0;
            int center = (int) Math.round(x);
            for (int y = head.top + 28; y <= footY + 3; y++) {
                int count = 0;
                for (int px = center - 7; px <= center + 7; px++) {
                    if (mask[y * width + px]) count++;
                }
                if (count >= 9) bodyRows++;
            }
            for (int y = (int) footY - 4; y <= footY + 10; y++) {
                if (surface[y * width + center - 17]) leftSupport++;
                if (surface[y * width + center + 17]) rightSupport++;
            }
            int supportRows = Math.max(leftSupport, rightSupport);
            int underFoot = 0;
            for (int y = (int) footY + 8; y <= footY + 12; y++) {
                for (int px = center - 6; px <= center + 6; px++) {
                    if (surface[y * width + px]) underFoot++;
                }
            }
            if (bodyRows < 34 || underFoot < 10) continue;
            if (supportRows < 9 && !narrowSupport(surface, width, center, (int) footY)) continue;
            double cost = Math.abs(head.width() - 23) + Math.abs(head.height() - 23)
                    + Math.abs(head.size - 380) / 120.0 - supportRows * .1;
            if (best == null || cost < best.cost) best = new Pawn(x, footY, cost, scale);
        }
        return best;
    }

    private static boolean narrowSupport(boolean[] surface, int width, int x, int footY) {
        int rows = 0;
        for (int y = footY + 13; y <= footY + 23; y++) {
            if (surface[y * width + x - 4] && surface[y * width + x + 4]) rows++;
        }
        return rows >= 8;
    }

    private static List<Component> components(boolean[] mask, int width, int first, int last, int bridge) {
        boolean[] visited = new boolean[mask.length];
        int[] queue = new int[mask.length];
        List<Component> result = new ArrayList<>();
        for (int start = first * width; start < last * width; start++) {
            if (!mask[start] || visited[start]) continue;
            int count = 1;
            queue[0] = start;
            visited[start] = true;
            Component component = new Component(start % width, start / width);
            for (int index = 0; index < count; index++) {
                int pos = queue[index];
                int x = pos % width, y = pos / width;
                component.include(x, y);
                for (int row = Math.max(first, y - bridge); row <= Math.min(last - 1, y + bridge); row++) {
                    for (int col = Math.max(0, x - bridge); col <= Math.min(width - 1, x + bridge); col++) {
                        int next = row * width + col;
                        if (mask[next] && !visited[next]) {
                            visited[next] = true;
                            queue[count++] = next;
                        }
                    }
                }
            }
            if (count > 80) result.add(component);
        }
        return result;
    }

    static int colorDistance(int a, int b) {
        return Math.max(Math.abs(red(a) - red(b)),
                Math.max(Math.abs(green(a) - green(b)), Math.abs(blue(a) - blue(b))));
    }

    private static int red(int value) { return (value >>> 16) & 255; }
    private static int green(int value) { return (value >>> 8) & 255; }
    private static int blue(int value) { return value & 255; }

    private static final class Component {
        int left, right, top, bottom, size;
        Component(int x, int y) { left = right = x; top = bottom = y; }
        void include(int x, int y) {
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
            size++;
        }
        int width() { return right - left + 1; }
        int height() { return bottom - top + 1; }
    }

    private static final class Pawn {
        final double x, footY, cost, scale;
        Pawn(double x, double footY, double cost, double scale) {
            this.x = x;
            this.footY = footY;
            this.cost = cost;
            this.scale = scale;
        }
    }
}

