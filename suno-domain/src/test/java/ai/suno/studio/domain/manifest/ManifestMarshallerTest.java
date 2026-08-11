package ai.suno.studio.domain.manifest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.JobStatus;
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.Track;
import org.junit.Test;

public class ManifestMarshallerTest {

    private final ManifestMarshaller marshaller = new ManifestMarshaller();

    @Test
    public void marshalsAndUnmarshalsManifest() {
        TrackManifest manifest = new TrackManifest();
        manifest.setTrackId("trk_8812");
        manifest.setTitle("Neon Drive");
        manifest.setArtistHandle("nightcoder");
        manifest.setPrompt("synthwave, neon drive");
        manifest.setStyleTags(Arrays.asList("synthwave", "neon drive"));
        manifest.setModelCheckpoint("chirp-v2");
        manifest.setSeed(Long.valueOf(4242L));
        manifest.setDurationSeconds(192);
        manifest.setSampleRate(44100);
        manifest.addStem(new StemDescriptor("drums", "s3://stems/trk_8812/drums.pcm", 1024L, -1.5d));

        String xml = marshaller.toXml(manifest);
        assertTrue(xml.contains("<trackId>trk_8812</trackId>"));
        assertTrue(xml.contains("schemaVersion=\"1.3\""));

        TrackManifest parsed = marshaller.fromXml(xml);
        assertEquals("trk_8812", parsed.getTrackId());
        assertEquals(2, parsed.getStyleTags().size());
        assertEquals(1, parsed.getStems().size());
        assertEquals("drums", parsed.getStems().get(0).getName());
        assertEquals("s3://stems/trk_8812/drums.pcm", parsed.getStems().get(0).getStorageKey());
    }

    @Test
    public void describesCompletedJob() {
        Artist artist = new Artist("nightcoder", "Night Coder", LicenseTier.STUDIO);
        Prompt prompt = new Prompt("synthwave, neon drive");
        prompt.addStyleTag("synthwave");
        prompt.setSeed(Long.valueOf(7L));

        GenerationJob job = new GenerationJob("job_1", artist, prompt);
        job.setModelCheckpoint("chirp-v2");
        job.transitionTo(JobStatus.RENDERING);
        job.transitionTo(JobStatus.MASTERING);

        Track track = new Track();
        track.setPublicId("trk_1");
        track.setTitle("Neon Drive");
        track.setDurationSeconds(180);
        track.setSampleRate(44100);
        track.setFingerprint("abc123");
        job.complete(track);

        TrackManifest manifest = marshaller.describe(job);
        assertEquals("trk_1", manifest.getTrackId());
        assertEquals("nightcoder", manifest.getArtistHandle());
        assertEquals("chirp-v2", manifest.getModelCheckpoint());
        assertEquals(Long.valueOf(7L), manifest.getSeed());
        assertEquals(1, manifest.getStyleTags().size());
    }
}
