package ai.suno.studio.generation.model;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ModelRegistryTest {

    @Test
    public void registersBuiltInAdapters() {
        ModelRegistry registry = new ModelRegistry();
        assertEquals(3, registry.size());
        assertTrue(registry.checkpointNames().contains("chirp-v2-retro"));
        assertEquals(44100, registry.require("chirp-v2").nativeSampleRate());
    }

    @Test
    public void unknownCheckpointFallsBackToDefault() {
        ModelRegistry registry = new ModelRegistry();
        assertEquals("chirp-v2", registry.resolveOrDefault("chirp-v9-experimental").checkpointName());
    }

    @Test(expected = IllegalArgumentException.class)
    public void requireRejectsUnknownCheckpoint() {
        new ModelRegistry().require("chirp-v9-experimental");
    }

    @Test
    public void filtersBySampleRate() {
        ModelRegistry registry = new ModelRegistry();
        assertEquals(2, registry.checkpointsAtLeast(44100).size());
        assertFalse(registry.checkpointsAtLeast(44100).contains("chirp-v2-lofi"));
    }

    @Test
    public void loadsAdapterNamedInProperty() {
        ModelRegistry registry = new ModelRegistry();
        registry.registerFromProperty(TestAdapter.class.getName());
        assertEquals("test-checkpoint", registry.require("test-checkpoint").checkpointName());
    }

    @Test
    public void missingAdapterClassIsLoggedNotFatal() {
        ModelRegistry registry = new ModelRegistry();
        registry.registerFromProperty("ai.suno.studio.generation.model.NotOnClasspath");
        assertEquals(3, registry.size());
    }

    @Test
    public void synthesisIsDeterministicForTheSameSeed() {
        ModelAdapter adapter = new ModelRegistry().require("chirp-v2");
        short[] first = adapter.synthesize("style: synthwave", "bass", 42L, 512);
        short[] second = adapter.synthesize("style: synthwave", "bass", 42L, 512);
        assertArrayEquals(first, second);
    }

    /** Stand-in for an adapter shipped in a separate jar. */
    public static class TestAdapter extends AbstractModelAdapter {

        public String checkpointName() {
            return "test-checkpoint";
        }

        public int nativeSampleRate() {
            return 48000;
        }
    }
}
