package ai.suno.studio.generation.model;

/**
 * Lo-fi checkpoint: renders at a reduced sample rate with few partials, which is
 * what gives it the dull, tape-like character.
 */
public class LoFiAdapter extends AbstractModelAdapter {

    public String checkpointName() {
        return "chirp-v2-lofi";
    }

    public int nativeSampleRate() {
        return 22050;
    }

    @Override
    protected int partials() {
        return 2;
    }

    @Override
    protected double stemGain(String stem) {
        return super.stemGain(stem) * 0.8d;
    }
}
