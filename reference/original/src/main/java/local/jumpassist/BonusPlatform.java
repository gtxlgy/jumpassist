package local.jumpassist;

/** Color samples on the projected tops and sides of the five bonus blocks. */
enum BonusPlatform {
    LUBAN("鲁班", 5, 2, new int[] {
            -61,-7,0xe25b62, -20,-23,0xe25b62, 15,20,0xe25b62, 38,1,0xe25b62, -23,86,0x592c26,
            6,-6,0xf3d36c, 21,-15,0xf5d368, 46,75,0x6382ae, 30,100,0xf2e0ca, -54,49,0x412812}),
    WECHAT_PAY("微信支付", 6, 2, new int[] {
            -56,-5,0xe0e0e0, 0,-26,0xe0e0e0, 23,5,0xe0e0e0, -17,20,0xe0e0e0,
            38,61,0x7b7b7b, 66,43,0x7a7a7a,
            -64,27,0x6eb37c, -56,32,0x6bb57a, -48,48,0x6eb27f, 27,52,0x51aa3c}),
    PINK("粉色礼盒", 5, 3, new int[] {
            -59,-2,0xf79ba6, -25,-13,0xf3aeb3, 11,-21,0xf4adb3, 39,4,0xf3aeb3, 0,24,0xf5aeb4,
            -74,44,0xc4878c, -44,66,0xb6757b, 26,71,0xe7a1a3, 53,58,0xe29a9d, 78,25,0xdb8a91}),
    CUBE("魔方", 5, 2, new int[] {
            -1,-39,0x779bf1, -35,-18,0x779bf1, -69,-1,0x779bf3, 36,-19,0x779bf1, 1,37,0x779bf1,
            -81,31,0xc6a035, -81,49,0xbe742d, -52,85,0xc6a033, 62,40,0xe17166, 74,69,0xe9b842}),
    RECORD("唱片机", 6, 2, new int[] {
            -34,-24,0x767676, -1,-38,0x767676, 32,-21,0x75757d, 2,18,0x767676,
            -34,-2,0x73767b, 42,65,0x746e62,
            -6,-18,0xce8678, -2,-5,0xe7d4b4, 8,-9,0xe6d2af, -62,46,0x4f463d});

    final String label;
    private final int baseCount;
    private final int minAccent;
    private final int[] samples;

    BonusPlatform(String label, int baseCount, int minAccent, int[] samples) {
        this.label = label;
        this.baseCount = baseCount;
        this.minAccent = minAccent;
        this.samples = samples;
    }

    static BonusPlatform match(int[] pixels, int width, int x, int y, int radius) {
        if (radius < 30) return null;
        BonusPlatform best = null;
        int bestCost = Integer.MAX_VALUE;
        int tolerance = Math.max(2, radius / 12);
        for (BonusPlatform block : values()) {
            for (int scale : new int[] {88, 100, 112}) {
                double unit = radius * scale / 10000.0;
                for (int dy = -tolerance; dy <= tolerance; dy += tolerance) {
                    for (int dx = -tolerance; dx <= tolerance; dx += tolerance) {
                        int cost = block.cost(pixels, width, x + dx, y + dy, unit);
                        if (cost < bestCost) {
                            best = block;
                            bestCost = cost;
                        }
                    }
                }
            }
        }
        return best;
    }

    private int cost(int[] pixels, int width, int x, int y, double unit) {
        int base = 0, accents = 0, sum = 0;
        for (int i = 0; i < samples.length; i += 3) {
            int px = x + (int) Math.round(samples[i] * unit);
            int py = y + (int) Math.round(samples[i + 1] * unit);
            if (px < 0 || px >= width || py < 0 || py >= pixels.length / width) return Integer.MAX_VALUE;
            int difference = BoardDetector.colorDistance(pixels[py * width + px], samples[i + 2]);
            sum += Math.min(65, difference);
            if (difference <= 29) {
                if (i / 3 < baseCount) base++;
                else accents++;
            }
        }
        return base >= baseCount - 1 && accents >= minAccent && base + accents >= 7
                ? sum : Integer.MAX_VALUE;
    }
}
