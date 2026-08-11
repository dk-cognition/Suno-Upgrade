package ai.suno.studio.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GenerationJobTest {

    @Test
    public void happyPathTransitions() {
        GenerationJob job = newJob();
        assertEquals(JobStatus.QUEUED, job.getStatus());
        job.transitionTo(JobStatus.RENDERING);
        job.transitionTo(JobStatus.MASTERING);
        job.complete(new Track());
        assertEquals(JobStatus.COMPLETED, job.getStatus());
        assertTrue(job.getStatus().isTerminal());
        assertTrue(job.renderMillis() >= 0L);
    }

    @Test(expected = IllegalStateException.class)
    public void cannotSkipRendering() {
        newJob().transitionTo(JobStatus.MASTERING);
    }

    @Test(expected = IllegalStateException.class)
    public void cannotLeaveTerminalState() {
        GenerationJob job = newJob();
        job.fail("model unavailable");
        job.transitionTo(JobStatus.RENDERING);
    }

    @Test
    public void failureCapturesReason() {
        GenerationJob job = newJob();
        job.transitionTo(JobStatus.RENDERING);
        job.fail("checkpoint chirp-v2 missing");
        assertEquals("checkpoint chirp-v2 missing", job.getFailureReason());
        assertEquals(JobStatus.FAILED, job.getStatus());
    }

    @Test
    public void renderMillisIsNegativeBeforeCompletion() {
        assertEquals(-1L, newJob().renderMillis());
    }

    @Test
    public void stemLimitFollowsLicenseTier() {
        Artist free = new Artist("casual", "Casual", LicenseTier.FREE);
        assertTrue(free.canRequestStems(2));
        assertFalse(free.canRequestStems(8));

        Artist studio = new Artist("pro", "Pro", LicenseTier.STUDIO);
        assertTrue(studio.canRequestStems(32));
        studio.setSuspended(true);
        assertFalse(studio.canRequestStems(2));
    }

    private static GenerationJob newJob() {
        Artist artist = new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR);
        return new GenerationJob("job_1", artist, new Prompt("synthwave"));
    }
}
