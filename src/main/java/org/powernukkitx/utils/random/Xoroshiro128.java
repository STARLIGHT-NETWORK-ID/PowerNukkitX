package org.powernukkitx.utils.random;

import com.google.common.base.Preconditions;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class Xoroshiro128 implements RandomSourceProvider {

    private static final long GOLDEN_RATIO_64 = -7046029254386353131L; // 0x9E3779B97F4A7C15L
    private static final long SILVER_RATIO_64 = 7640891576956012809L;  // 0x6A09E667F3BCC909L

    private long seed;
    private long initS0;
    private long initS1;

    private long s0;
    private long s1;

    public Xoroshiro128() {
        this(System.nanoTime());
    }

    public Xoroshiro128(long seed) {
        this.setSeed(seed);
    }

    public Xoroshiro128(long s0, long s1) {
        if ((s0 | s1) == 0L) {
            s0 = GOLDEN_RATIO_64;
            s1 = SILVER_RATIO_64;
        }
        this.seed = s0 ^ s1;
        this.initS0 = s0;
        this.initS1 = s1;
        this.s0 = s0;
        this.s1 = s1;
    }

    @Override
    public Xoroshiro128 fork() {
        return new Xoroshiro128(nextLong(), nextLong());
    }

    public PositionalRandomFactory forkPositional() {
        return new PositionalRandomFactory(nextLong(), nextLong());
    }

    @Override
    public Xoroshiro128 identical() {
        Xoroshiro128 copy = new Xoroshiro128(this.initS0, this.initS1);
        copy.seed = this.seed;
        return copy;
    }

    @Override
    public int nextInt() {
        return (int) nextLong() & Integer.MAX_VALUE;
    }

    @Override
    public int nextInt(int max) {
        if (max <= 0) return 0;
        long l = nextLong() & 0xFFFFFFFFL;
        long m = l * (long) max;
        long n = m & 0xFFFFFFFFL;
        if (n < (long) max) {
            int j = Integer.remainderUnsigned(~max + 1, max);
            while (n < (long) j) {
                l = nextLong() & 0xFFFFFFFFL;
                m = l * (long) max;
                n = m & 0xFFFFFFFFL;
            }
        }
        return (int) (m >>> 32);
    }

    @Override
    public int nextInt(int min, int max) {
        Preconditions.checkArgument(max >= min, "max must be greater than or equal to min");
        if (max == min) return min;

        long span = (long) max - min;
        return (int) (min + Long.remainderUnsigned(nextLong(), span));
    }

    public int nextBoundedInt(int max) {
        return nextInt(max + 1);
    }

    @Override
    public int nextExclusiveInt(int bound) {
        return nextInt(bound);
    }

    @Override
    public long nextLong() {
        long i = this.s0;
        long j = this.s1;
        long k = rotateLeft(i + j, 17) + i;
        j ^= i;
        this.s0 = rotateLeft(i, 49) ^ j ^ j << 21;
        this.s1 = rotateLeft(j, 28);
        return k;
    }

    @Override
    public boolean nextBoolean() {
        return (nextLong() & 1L) != 0L;
    }

    @Override
    public float nextFloat() {
        return (float) ((nextLong() >>> 40) * (1.0 / (1L << 24)));
    }

    @Override
    public double nextDouble() {
        long bits = nextLong() >>> 11;
        return bits * (1.0 / (1L << 53));
    }

    @Override
    public double nextGaussian() {
        double u1 = nextDouble();
        double u2 = nextDouble();
        return Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2 * Math.PI * u2);
    }

    @Override
    public Xoroshiro128 setSeed(long seed) {
        this.seed = seed;
        long[] st = upgradeSeedTo128bit(seed);
        this.initS0 = st[0];
        this.initS1 = st[1];
        this.s0 = st[0];
        this.s1 = st[1];
        return this;
    }

    @Override
    public long getSeed() {
        return this.seed;
    }

    private static long rotateLeft(long x, int k) {
        return (x << k) | (x >>> (64 - k));
    }

    private static long mixStafford13(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static long[] upgradeSeedTo128bit(long seed) {
        long l = seed ^ SILVER_RATIO_64;
        long m = l + GOLDEN_RATIO_64;
        long lo = mixStafford13(l);
        long hi = mixStafford13(m);
        if ((lo | hi) == 0L) {
            lo = GOLDEN_RATIO_64;
            hi = SILVER_RATIO_64;
        }
        return new long[]{lo, hi};
    }

    public static final class PositionalRandomFactory {
        private final long seedLo;
        private final long seedHi;

        public PositionalRandomFactory(long seedLo, long seedHi) {
            this.seedLo = seedLo;
            this.seedHi = seedHi;
        }

        public Xoroshiro128 fromHashOf(String name) {
            try {
                byte[] digest = MessageDigest.getInstance("MD5").digest(name.getBytes(StandardCharsets.UTF_8));
                ByteBuffer bb = ByteBuffer.wrap(digest).order(ByteOrder.BIG_ENDIAN);
                long lo = bb.getLong();
                long hi = bb.getLong();
                return new Xoroshiro128(lo ^ this.seedLo, hi ^ this.seedHi);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("MD5 algorithm unavailable", e);
            }
        }

        public Xoroshiro128 at(int x, int y, int z) {
            long posHash = getPositionSeed(x, y, z);
            return new Xoroshiro128(posHash ^ this.seedLo, this.seedHi);
        }

        public static long getPositionSeed(int x, int y, int z) {
            long l = (long) (x * 3129871) ^ (long) z * 116129781L ^ (long) y;
            l = l * l * 42317861L + l * 11L;
            return l >> 16;
        }
    }
}
