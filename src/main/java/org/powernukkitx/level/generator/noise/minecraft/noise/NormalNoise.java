package org.powernukkitx.level.generator.noise.minecraft.noise;

import org.powernukkitx.utils.random.RandomSourceProvider;

public class NormalNoise {

    private static final double INPUT_FACTOR = 1.0181268882175227D;
    private final PerlinNoise first;
    private final PerlinNoise second;
    private final double valueFactor;
    private final double maxValue;

    public NormalNoise(RandomSourceProvider random, int firstOctave, float[] amplitudes) {
        this(random, firstOctave, toDoubleArray(amplitudes));
    }

    public NormalNoise(RandomSourceProvider random, int firstOctave, double[] amplitudes) {
        double[] octaveAmplitudes = amplitudes.clone();
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;

        for (int i = 0; i < octaveAmplitudes.length; i++) {
            double amplitude = octaveAmplitudes[i];
            if (amplitude != 0.0D) {
                min = Math.min(min, i);
                max = Math.max(max, i);
            }
        }

        this.first = new PerlinNoise(random, firstOctave, octaveAmplitudes);
        this.second = new PerlinNoise(random, firstOctave, octaveAmplitudes);
        this.valueFactor = 1.0D / 6.0D / expectedDeviation(max - min);
        this.maxValue = (this.first.maxValue() + this.second.maxValue()) * this.valueFactor;
    }

    private static double[] toDoubleArray(float[] amplitudes) {
        double[] out = new double[amplitudes.length];
        for (int i = 0; i < amplitudes.length; i++) {
            out[i] = amplitudes[i];
        }
        return out;
    }

    public double getValueDouble(double x, double y, double z) {
        double x2 = x * INPUT_FACTOR;
        double y2 = y * INPUT_FACTOR;
        double z2 = z * INPUT_FACTOR;
        return (this.first.getValue(x, y, z) + this.second.getValue(x2, y2, z2)) * this.valueFactor;
    }

    public float getValue(double x, double y, double z) {
        return (float) getValueDouble(x, y, z);
    }

    public double getMax() {
        return this.maxValue;
    }

    private static double expectedDeviation(int octaveSpan) {
        return 0.1D * (1.0D + 1.0D / (octaveSpan + 1.0D));
    }
}
