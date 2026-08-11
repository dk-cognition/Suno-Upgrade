package ai.suno.studio.persistence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Date;
import java.util.List;
import java.util.Properties;

import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.AudioFormat;
import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.JobStatus;
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.domain.PlayEvent;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.entity.GenerationJobEntity;
import ai.suno.studio.persistence.entity.PlayEventEntity;
import ai.suno.studio.common.time.LegacyDates;
import org.hibernate.SessionFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Exercises the persistence layer against an in-memory H2 database created
 * fresh for each test.
 */
public class CatalogRepositoryTest {

    private SessionFactory sessionFactory;
    private CatalogRepository repository;

    @Before
    public void setUp() {
        Properties overrides = new Properties();
        overrides.setProperty("hibernate.connection.url",
                "jdbc:h2:mem:suno-test-" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        overrides.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        sessionFactory = HibernateSessionFactory.build(overrides);
        repository = new CatalogRepository(sessionFactory);
    }

    @After
    public void tearDown() {
        if (sessionFactory != null) {
            sessionFactory.close();
        }
    }

    @Test
    public void savesAndReadsArtist() {
        Artist saved = repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.STUDIO));
        assertNotNull(saved.getId());

        Artist found = repository.findArtist("nightcoder");
        assertEquals("Night Coder", found.getDisplayName());
        assertEquals(LicenseTier.STUDIO, found.getLicenseTier());
        assertNull(repository.findArtist("nobody"));
    }

    @Test
    public void savingArtistTwiceUpdatesTheSameRow() {
        repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.FREE));
        repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR));
        assertEquals(1L, repository.artists().count());
        assertEquals(LicenseTier.CREATOR, repository.findArtist("nightcoder").getLicenseTier());
    }

    @Test
    public void savesTrackWithPromptAndFindsDuplicateByFingerprint() {
        repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR));
        repository.saveTrack(track("trk_1", "Neon Drive", "fp-1", 120));

        Track found = repository.findTrack("trk_1");
        assertEquals("Neon Drive", found.getTitle());
        assertEquals("nightcoder", found.getArtist().getHandle());
        assertEquals(2, found.getPrompt().getStyleTags().size());

        assertEquals("trk_1", repository.findDuplicate("fp-1").getPublicId());
        assertNull(repository.findDuplicate("fp-unknown"));
    }

    @Test
    public void listsArtistCatalogAndTrending() {
        repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR));
        repository.saveTrack(track("trk_1", "Neon Drive", "fp-1", 10));
        repository.saveTrack(track("trk_2", "Chrome Sunset", "fp-2", 900));

        List<Track> catalog = repository.listArtistCatalog("nightcoder");
        assertEquals(2, catalog.size());

        List<Track> trending = repository.listTrending(LegacyDates.plusDays(new Date(), -1), 10);
        assertEquals("trk_2", trending.get(0).getPublicId());
    }

    @Test
    public void incrementsPlayCount() {
        repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR));
        repository.saveTrack(track("trk_1", "Neon Drive", "fp-1", 5));
        assertEquals(1, repository.tracks().incrementPlayCount("trk_1", 7L));
        assertEquals(12L, repository.findTrack("trk_1").getPlayCount());
    }

    @Test
    public void enqueuesAndClaimsJobs() {
        Artist artist = repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR));
        GenerationJob job = new GenerationJob("job_1", artist, new Prompt("synthwave, neon drive"));
        job.setModelCheckpoint("chirp-v2");
        repository.enqueue(job);
        assertEquals(1L, repository.queueDepth());

        GenerationJobEntity claimed = repository.jobs().claimNextQueued("worker-a");
        assertEquals("job_1", claimed.getJobId());
        assertEquals(JobStatus.RENDERING, claimed.getStatus());
        assertEquals(0L, repository.queueDepth());
        assertNull(repository.jobs().claimNextQueued("worker-b"));
    }

    @Test
    public void marksJobFailed() {
        Artist artist = repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR));
        repository.enqueue(new GenerationJob("job_9", artist, new Prompt("ambient")));
        repository.jobs().markFailed("job_9", "checkpoint missing");

        GenerationJobEntity job = repository.jobs().findByJobId("job_9");
        assertEquals(JobStatus.FAILED, job.getStatus());
        assertEquals("checkpoint missing", job.getFailureReason());
    }

    @Test
    public void aggregatesMonetizableStreamsPerTrack() {
        Date day = LegacyDates.parsePartnerTimestamp("20180914T131500Z");
        java.util.List<PlayEventEntity> events = new java.util.ArrayList<PlayEventEntity>();
        events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_1", 45, true, day)));
        events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_1", 90, true, day)));
        events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_1", 5, true, day)));
        events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_2", 60, false, day)));
        assertEquals(4, repository.playEvents().saveAll(events));

        Date[] window = LegacyDates.royaltyWindow(day);
        List<Object[]> rows = repository.playEvents().countMonetizableByTrack(window[0], window[1]);
        assertEquals(1, rows.size());
        assertEquals("trk_1", rows.get(0)[0]);
        assertEquals(2L, ((Number) rows.get(0)[1]).longValue());
    }

    @Test
    public void purgesOldPlayEvents() {
        Date old = LegacyDates.parsePartnerTimestamp("20170101T000000Z");
        java.util.List<PlayEventEntity> events = new java.util.ArrayList<PlayEventEntity>();
        events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_1", 45, true, old)));
        events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_1", 45, true, new Date())));
        repository.playEvents().saveAll(events);

        assertEquals(1, repository.playEvents().purgeBefore(LegacyDates.parsePartnerTimestamp("20180101T000000Z")));
        assertEquals(1L, repository.playEvents().count());
    }

    @Test
    public void findsMonetizedArtistsOnly() {
        repository.saveArtist(new Artist("casual", "Casual", LicenseTier.FREE));
        repository.saveArtist(new Artist("pro", "Pro", LicenseTier.STUDIO));
        Artist suspended = new Artist("banned", "Banned", LicenseTier.STUDIO);
        suspended.setSuspended(true);
        repository.saveArtist(suspended);

        assertEquals(1, repository.artists().findMonetizedArtists().size());
        assertTrue(repository.artists().searchByDisplayName("pro").size() == 1);
    }

    private static Track track(String publicId, String title, String fingerprint, long playCount) {
        Prompt prompt = new Prompt("synthwave, neon drive");
        prompt.addStyleTag("synthwave");
        prompt.addStyleTag("neon drive");

        Track track = new Track();
        track.setPublicId(publicId);
        track.setTitle(title);
        track.setArtist(new Artist("nightcoder", "Night Coder", LicenseTier.CREATOR));
        track.setPrompt(prompt);
        track.setFormat(AudioFormat.MP3_320);
        track.setDurationSeconds(180);
        track.setSampleRate(44100);
        track.setFingerprint(fingerprint);
        track.setStorageKey("s3://suno-audio/" + publicId + ".mp3");
        track.setPlayCount(playCount);
        track.setLicenseTier(LicenseTier.CREATOR);
        track.setCreatedAt(new Date());
        return track;
    }
}
