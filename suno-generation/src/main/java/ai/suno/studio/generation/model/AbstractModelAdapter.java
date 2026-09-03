package ai.suno.studio.generation.model;

import java.util.Random;

/**
 * Shared synthesis scaffolding: a seeded oscillator bank whose partials are
 * derived from the prompt hash, so the same prompt and seed always produce the
 * same audio.
 */
public abstract class AbstractModelAdapter implements ModelAdapter {

    /** Relative gain applied to each known stem. */
    protected double stemGain(String stem) {
        if ("drums".equals(stem)) {
            return 0.9d;
        }
        if ("bass".equals(stem)) {
            return 0.8d;
        }
        if ("vocals".equals(stem)) {
            return 0.7d;
        }
        return 0.5d;
    }

    /** Base frequency in Hz for the stem, before prompt detuning. */
    protected double baseFrequency(String stem) {
        if ("bass".equals(stem)) {
            return 55.0d;
        }
        if ("drums".equals(stem)) {
            return 110.0d;
        }
        if ("vocals".equals(stem)) {
            return 440.0d;
        }
        return 220.0d;
    }

    /** How often (in samples) the synthesis loop polls for interruption. */
    private static final int INTERRUPT_CHECK_MASK = 4095;

    /**
     * Renders one stem. Honours thread interruption so a stale render can be
     * cancelled by the janitor without leaking the worker slot.
     */
    public short[] synthesize(String expandedPrompt, String stem, long seed, int samples) {
        Random random = new Random(seed ^ hashPrompt(expandedPrompt));
        double frequency = baseFrequency(stem) * (1.0d + (random.nextDouble() - 0.5d) * detuneRange());
        double gain = stemGain(stem) * (0.9d + random.nextDouble() * 0.1d);
        short[] pcm = new short[samples];
        for (int i = 0; i < samples; i++) {
            if ((i & INTERRUPT_CHECK_MASK) == 0 && Thread.interrupted()) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("render of stem " + stem + " interrupted after " + i + " samples");
            }
            double t = (double) i / (double) nativeSampleRate();
            double value = 0.0d;
            for (int partial = 1; partial <= partials(); partial++) {
                value += Math.sin(2 * Math.PI * frequency * partial * t) / partial;
            }
            value *= envelope(i, samples) * gain;
            pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value * Short.MAX_VALUE / 2));
        }
        return pcm;
    }

    /** Amount of prompt driven detuning, as a fraction of the base frequency. */
    protected double detuneRange() {
        return 0.02d;
    }

    /** Number of harmonic partials the checkpoint renders. */
    protected int partials() {
        return 4;
    }

    /** Simple attack/release envelope so stems do not click at the edges. */
    protected double envelope(int index, int total) {
        int fade = Math.max(1, total / 100);
        if (index < fade) {
            return (double) index / (double) fade;
        }
        if (index > total - fade) {
            return (double) (total - index) / (double) fade;
        }
        return 1.0d;
    }

    protected long hashPrompt(String expandedPrompt) {
        if (expandedPrompt == null) {
            return 0L;
        }
        long hash = 1125899906842597L;
        for (int i = 0; i < expandedPrompt.length(); i++) {
            hash = 31L * hash + expandedPrompt.charAt(i);
        }
        return hash;
    }
}
