package ai.suno.studio.generation.audio;

/**
 * Level measurements used by the mastering chain and by the QA screens.
 */
public final class WaveformStatistics {

    private final double peak;
    private final double rms;
    private final int clippedSamples;
    private final int zeroCrossings;

    private WaveformStatistics(double peak, double rms, int clippedSamples, int zeroCrossings) {
        this.peak = peak;
        this.rms = rms;
        this.clippedSamples = clippedSamples;
        this.zeroCrossings = zeroCrossings;
    }

    public static WaveformStatistics of(short[] samples) {
        if (samples == null || samples.length == 0) {
            return new WaveformStatistics(0.0d, 0.0d, 0, 0);
        }
        double peak = 0.0d;
        double squareSum = 0.0d;
        int clipped = 0;
        int crossings = 0;
        for (int i = 0; i < samples.length; i++) {
            double normalized = (double) samples[i] / (double) Short.MAX_VALUE;
            double magnitude = Math.abs(normalized);
            if (magnitude > peak) {
                peak = magnitude;
            }
            squareSum += normalized * normalized;
            if (samples[i] == Short.MAX_VALUE || samples[i] == Short.MIN_VALUE) {
                clipped++;
            }
            if (i > 0 && ((samples[i - 1] < 0 && samples[i] >= 0) || (samples[i - 1] >= 0 && samples[i] < 0))) {
                crossings++;
            }
        }
        return new WaveformStatistics(peak, Math.sqrt(squareSum / samples.length), clipped, crossings);
    }

    public double peak() {
        return peak;
    }

    public double rms() {
        return rms;
    }

    public int clippedSamples() {
        return clippedSamples;
    }

    public int zeroCrossings() {
        return zeroCrossings;
    }

    public double peakDbfs() {
        return toDbfs(peak);
    }

    public double rmsDbfs() {
        return toDbfs(rms);
    }

    /** Rough pitch estimate from the zero crossing rate. */
    public double estimatedFrequency(int sampleRate, int sampleCount) {
        if (sampleCount <= 0) {
            return 0.0d;
        }
        return (double) zeroCrossings * sampleRate / (2.0d * sampleCount);
    }

    public boolean isSilent() {
        return rms < 0.0001d;
    }

    private static double toDbfs(double linear) {
        if (linear <= 0.0d) {
            return -144.0d;
        }
        return 20.0d * Math.log10(linear);
    }

    @Override
    public String toString() {
        return "peak=" + String.format("%.2f", Double.valueOf(peakDbfs()))
                + "dBFS rms=" + String.format("%.2f", Double.valueOf(rmsDbfs()))
                + "dBFS clipped=" + clippedSamples;
    }
}
