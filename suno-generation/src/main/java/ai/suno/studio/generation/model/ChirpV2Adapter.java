package ai.suno.studio.generation.model;

/**
 * Default general purpose checkpoint.
 */
public class ChirpV2Adapter extends AbstractModelAdapter {

    public String checkpointName() {
        return "chirp-v2";
    }

    public int nativeSampleRate() {
        return 44100;
    }
}
