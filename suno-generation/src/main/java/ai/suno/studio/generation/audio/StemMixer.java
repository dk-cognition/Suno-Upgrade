package ai.suno.studio.generation.audio;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.log4j.Logger;

import ai.suno.studio.common.reflect.UnsafeSampleBuffer;

/**
 * Mixes the individual stems down to a single mono buffer.
 *
 * <p>The mix happens in off-heap buffers ({@link UnsafeSampleBuffer}) because a
 * 32 stem, four minute render would otherwise churn hundreds of megabytes of
 * short arrays through the young generation mid-request.</p>
 */
public class StemMixer {

    private static final Logger LOG = Logger.getLogger(StemMixer.class);

    private final Map<String, Double> gains = new LinkedHashMap<String, Double>();

    /** Sets the linear gain applied to a stem during mixdown. */
    public StemMixer withGain(String stem, double gain) {
        gains.put(stem, Double.valueOf(gain));
        return this;
    }

    public double gainFor(String stem) {
        Double gain = gains.get(stem);
        return gain == null ? 1.0d : gain.doubleValue();
    }

    /**
     * Mixes the given stems. All stems are expected to be the same length; a
     * shorter stem is treated as silence past its end.
     */
    public short[] mix(Map<String, short[]> stems) {
        if (stems.isEmpty()) {
            return new short[0];
        }
        int length = longestStem(stems);
        UnsafeSampleBuffer accumulator = new UnsafeSampleBuffer(length);
        try {
            Iterator<Map.Entry<String, short[]>> it = stems.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, short[]> entry = it.next();
                addStem(accumulator, entry.getKey(), entry.getValue(), stems.size());
            }
            return accumulator.toArray();
        } finally {
            accumulator.free();
        }
    }

    private void addStem(UnsafeSampleBuffer accumulator, String stem, short[] samples, int stemCount) {
        double gain = gainFor(stem) / Math.sqrt(stemCount);
        for (int i = 0; i < samples.length; i++) {
            int mixed = (int) Math.round(accumulator.get(i) + samples[i] * gain);
            if (mixed > Short.MAX_VALUE) {
                mixed = Short.MAX_VALUE;
            } else if (mixed < Short.MIN_VALUE) {
                mixed = Short.MIN_VALUE;
            }
            accumulator.put(i, (short) mixed);
        }
        LOG.debug("mixed stem " + stem + " at gain " + String.format("%.3f", Double.valueOf(gain)));
    }

    private int longestStem(Map<String, short[]> stems) {
        int length = 0;
        Iterator<short[]> it = stems.values().iterator();
        while (it.hasNext()) {
            short[] samples = it.next();
            if (samples.length > length) {
                length = samples.length;
            }
        }
        return length;
    }
}
