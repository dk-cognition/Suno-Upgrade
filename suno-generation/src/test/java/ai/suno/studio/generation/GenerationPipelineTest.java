package ai.suno.studio.generation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;
import java.util.Map;

import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.AudioFormat;
import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.JobStatus;
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.Track;
import ai.suno.studio.generation.audio.WaveformStatistics;
import ai.suno.studio.generation.model.ModelRegistry;
import ai.suno.studio.generation.prompt.PromptTemplateEngine;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class GenerationPipelineTest {

    private GenerationPipeline pipeline;

    @Before
    public void setUp() {
        pipeline = new GenerationPipeline(new ModelRegistry(), new PromptTemplateEngine(), 2);
    }

    @After
    public void tearDown() {
        pipeline.shutdown();
    }

    @Test
    public void rendersJobEndToEnd() {
        GenerationJob job = job("synthwave, neon drive", 4);
        Track track = pipeline.render(job, 1);

        assertEquals(JobStatus.COMPLETED, job.getStatus());
        assertEquals("chirp-v2-retro", job.getModelCheckpoint());
        assertNotNull(track.getFingerprint());
        assertEquals(44100, track.getSampleRate());
        assertEquals(1, track.getDurationSeconds());
        assertEquals(AudioFormat.MP3_320, track.getFormat());
        assertEquals(LicenseTier.STUDIO, track.getLicenseTier());
        assertTrue(track.getStorageKey().endsWith(".mp3"));
    }

    @Test
    public void sameSeedProducesSameFingerprint() {
        GenerationJob first = job("lo-fi", 2);
        GenerationJob second = job("lo-fi", 2);
        assertEquals(pipeline.render(first, 1).getFingerprint(), pipeline.render(second, 1).getFingerprint());
    }

    @Test
    public void differentSeedProducesDifferentAudio() {
        GenerationJob first = job("lo-fi", 2);
        GenerationJob second = job("lo-fi", 2);
        second.getPrompt().setSeed(Long.valueOf(9999L));
        assertFalse(pipeline.render(first, 1).getFingerprint()
                .equals(pipeline.render(second, 1).getFingerprint()));
    }

    @Test
    public void masteredAudioIsBelowTheDeliveryCeiling() {
        GenerationJob job = job("orchestral", 3);
        pipeline.render(job, 1);
        Map<String, short[]> stems = pipeline.renderStems(
                new ModelRegistry().require("chirp-v2"), "style: orchestral", 1L, 4410, 3);
        assertEquals(3, stems.size());
        WaveformStatistics statistics = WaveformStatistics.of(stems.get("drums"));
        assertTrue(statistics.peakDbfs() <= 0.0d);
    }

    @Test
    public void stemNamesAreCappedAtTheKnownStems() {
        assertEquals(1, GenerationPipeline.stemNames(0).size());
        List<String> six = GenerationPipeline.stemNames(99);
        assertEquals(6, six.size());
        assertEquals("drums", six.get(0));
    }

    @Test
    public void loFiCheckpointRendersAtItsNativeRate() {
        GenerationJob job = job("lo-fi", 2);
        Track track = pipeline.render(job, 1);
        assertEquals(22050, track.getSampleRate());
    }

    @Test
    public void rejectsRendersLongerThanTheConfiguredCeiling() {
        GenerationPipeline capped = new GenerationPipeline(new ModelRegistry(), new PromptTemplateEngine(), 1, 30);
        try {
            capped.render(job("ambient", 2), 31);
            fail("expected the duration cap to be enforced");
        } catch (IllegalArgumentException expected) {
            assertEquals("renders are limited to 30 seconds", expected.getMessage());
        } finally {
            capped.shutdown();
        }
    }

    private static GenerationJob job(String promptText, int stems) {
        Artist artist = new Artist("nightcoder", "Night Coder", LicenseTier.STUDIO);
        Prompt prompt = new Prompt(promptText);
        String[] tags = promptText.split(",");
        for (int i = 0; i < tags.length; i++) {
            prompt.addStyleTag(tags[i].trim());
        }
        prompt.setSeed(Long.valueOf(4242L));
        GenerationJob job = new GenerationJob("job_" + promptText.hashCode() + "_" + stems, artist, prompt);
        job.setRequestedStems(stems);
        return job;
    }
}
