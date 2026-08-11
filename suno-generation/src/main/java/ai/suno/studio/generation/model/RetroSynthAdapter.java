package ai.suno.studio.generation.model;

/**
 * Retro/synthwave checkpoint: brighter harmonics and heavier detuning than the
 * general purpose model.
 */
public class RetroSynthAdapter extends AbstractModelAdapter {

    public String checkpointName() {
        return "chirp-v2-retro";
    }

    public int nativeSampleRate() {
        return 44100;
    }

    @Override
    protected int partials() {
        return 8;
    }

    @Override
    protected double detuneRange() {
        return 0.06d;
    }
}
