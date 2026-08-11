package ai.suno.studio.generation.audio;

import org.apache.log4j.Logger;

/**
 * Final level processing applied to the mixdown: DC removal, peak normalisation
 * to the delivery target and a soft limiter.
 */
public class MasteringChain {

    private static final Logger LOG = Logger.getLogger(MasteringChain.class);

    /** Delivery target, matching the streaming platforms' loudness ceiling. */
    public static final double TARGET_PEAK_DBFS = -1.0d;

    private final double targetPeakDbfs;

    public MasteringChain() {
        this(TARGET_PEAK_DBFS);
    }

    public MasteringChain(double targetPeakDbfs) {
        this.targetPeakDbfs = targetPeakDbfs;
    }

    public short[] master(short[] mixdown) {
        short[] work = removeDcOffset(mixdown);
        work = normalize(work);
        return limit(work);
    }

    short[] removeDcOffset(short[] samples) {
        if (samples.length == 0) {
            return samples;
        }
        long sum = 0L;
        for (int i = 0; i < samples.length; i++) {
            sum += samples[i];
        }
        int offset = (int) (sum / samples.length);
        if (offset == 0) {
            return samples;
        }
        short[] out = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            out[i] = clamp(samples[i] - offset);
        }
        return out;
    }

    short[] normalize(short[] samples) {
        WaveformStatistics statistics = WaveformStatistics.of(samples);
        if (statistics.isSilent()) {
            LOG.warn("mixdown is silent; skipping normalisation");
            return samples;
        }
        double targetLinear = Math.pow(10.0d, targetPeakDbfs / 20.0d);
        double gain = targetLinear / statistics.peak();
        short[] out = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            out[i] = clamp((int) Math.round(samples[i] * gain));
        }
        LOG.debug("normalised mixdown with gain " + String.format("%.3f", Double.valueOf(gain)));
        return out;
    }

    /** Soft knee limiter that tames the few samples above the ceiling. */
    short[] limit(short[] samples) {
        double ceiling = Math.pow(10.0d, targetPeakDbfs / 20.0d) * Short.MAX_VALUE;
        short[] out = new short[samples.length];
        for (int i = 0; i < samples.length; i++) {
            double value = samples[i];
            double magnitude = Math.abs(value);
            if (magnitude > ceiling) {
                double excess = magnitude - ceiling;
                magnitude = ceiling + excess / (1.0d + excess / ceiling);
                value = value < 0 ? -magnitude : magnitude;
            }
            out[i] = clamp((int) Math.round(value));
        }
        return out;
    }

    private static short clamp(int value) {
        if (value > Short.MAX_VALUE) {
            return Short.MAX_VALUE;
        }
        if (value < Short.MIN_VALUE) {
            return Short.MIN_VALUE;
        }
        return (short) value;
    }
}
