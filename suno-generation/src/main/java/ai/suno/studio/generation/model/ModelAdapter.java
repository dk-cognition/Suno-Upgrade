package ai.suno.studio.generation.model;

/**
 * A model checkpoint that can synthesise audio from an expanded prompt.
 *
 * <p>Adapters are loaded reflectively by {@link ModelRegistry}, so every
 * implementation must keep a public no-argument constructor.</p>
 */
public interface ModelAdapter {

    /** Checkpoint name this adapter serves, e.g. {@code chirp-v2-retro}. */
    String checkpointName();

    /** Native sample rate of the checkpoint. */
    int nativeSampleRate();

    /**
     * Synthesises mono PCM for one stem.
     *
     * @param expandedPrompt output of the prompt template engine
     * @param stem           stem name, e.g. {@code drums}
     * @param seed           deterministic seed
     * @param samples        number of samples to produce
     */
    short[] synthesize(String expandedPrompt, String stem, long seed, int samples);
}
