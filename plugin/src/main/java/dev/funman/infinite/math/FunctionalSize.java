package dev.funman.infinite.math;

/**
 * Caps each seed's coordinates so float32 error at the rim stays usable.
 *
 * Entity positions on Java are doubles, but Bedrock (Geyser) and the GPU
 * camera still use float32. ULP at magnitude 2^e is 2^(e-23). Requiring
 * ULP ≤ {@code minPrecision} yields |x| &lt; 2^(23 + log2(minPrecision)).
 */
public final class FunctionalSize {
    private static final int FLOAT32_MANTISSA = 23;

    private FunctionalSize() {}

    public static int maxAbsCoord(double minPrecisionBlocks) {
        if (!(minPrecisionBlocks > 0.0) || minPrecisionBlocks > 1.0) {
            throw new IllegalArgumentException("minPrecisionBlocks must be in (0, 1]: " + minPrecisionBlocks);
        }
        double log2p = Math.log(minPrecisionBlocks) / Math.log(2.0);
        int exponent = (int) Math.floor(FLOAT32_MANTISSA + log2p);
        if (exponent < 8) {
            exponent = 8;
        }
        long max = 1L << exponent;
        if (max > 29_999_984L) {
            max = 29_999_984L;
        }
        return (int) max;
    }

    /**
     * Playable half-extent for Overworld/End. Multiple of {@code netherScale}
     * so the nether rim is an integer and 2H is chunk-aligned (16-block).
     */
    public static int playableHalf(int maxAbs, int overhangBlocks, int netherScale) {
        if (netherScale < 1) {
            throw new IllegalArgumentException("netherScale");
        }
        // H is a multiple of netherScale (integer nether rim) and of 8, so 2H is a whole number of chunks.
        int step = lcm(netherScale, 8);
        int minimum = netherScale * 16;
        int raw = maxAbs - Math.max(0, overhangBlocks);
        if (raw < minimum) {
            raw = minimum;
        }
        int aligned = raw - Math.floorMod(raw, step);
        if (aligned < minimum) {
            int remainder = Math.floorMod(minimum, step);
            aligned = remainder == 0 ? minimum : minimum + (step - remainder);
        }
        return aligned;
    }

    private static int lcm(int a, int b) {
        return a / gcd(a, b) * b;
    }

    private static int gcd(int a, int b) {
        a = Math.abs(a);
        b = Math.abs(b);
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    public static int netherHalf(int overworldHalf, int netherScale) {
        return overworldHalf / netherScale;
    }
}
