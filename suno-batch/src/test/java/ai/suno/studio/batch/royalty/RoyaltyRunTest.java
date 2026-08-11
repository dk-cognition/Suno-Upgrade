package ai.suno.studio.batch.royalty;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;

import ai.suno.studio.batch.job.PlayCountRollupJob;
import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.domain.PlayEvent;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.RoyaltyLine;
import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.HibernateSessionFactory;
import ai.suno.studio.persistence.entity.PlayEventEntity;
import org.apache.commons.io.FileUtils;
import org.hibernate.SessionFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * End to end check of the nightly royalty run against an in-memory database.
 */
public class RoyaltyRunTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    private SessionFactory sessionFactory;
    private CatalogRepository repository;
    private Date accountingDay;

    @Before
    public void setUp() {
        Properties overrides = new Properties();
        overrides.setProperty("hibernate.connection.url",
                "jdbc:h2:mem:suno-batch-" + System.nanoTime() + ";DB_CLOSE_DELAY=-1");
        overrides.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        sessionFactory = HibernateSessionFactory.build(overrides);
        repository = new CatalogRepository(sessionFactory);
        accountingDay = LegacyDates.parsePartnerTimestamp("20180914T131500Z");

        repository.saveArtist(new Artist("nightcoder", "Night Coder", LicenseTier.STUDIO));
        repository.saveArtist(new Artist("casual", "Casual", LicenseTier.FREE));
        repository.saveTrack(track("trk_1", "Neon Drive", "nightcoder", LicenseTier.STUDIO));
        repository.saveTrack(track("trk_2", "Rainy Window", "casual", LicenseTier.FREE));

        List<PlayEventEntity> events = new ArrayList<PlayEventEntity>();
        for (int i = 0; i < 100; i++) {
            events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_1", 90, true, accountingDay)));
        }
        for (int i = 0; i < 10; i++) {
            events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_1", 5, true, accountingDay)));
        }
        for (int i = 0; i < 40; i++) {
            events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_2", 60, true, accountingDay)));
        }
        events.add(PlayEventEntity.fromDomain(new PlayEvent("trk_gone", 60, true, accountingDay)));
        repository.playEvents().saveAll(events);
    }

    @After
    public void tearDown() {
        if (sessionFactory != null) {
            sessionFactory.close();
        }
    }

    @Test
    public void calculatesOneLinePerTrack() {
        List<RoyaltyLine> lines = new RoyaltyCalculator(repository).calculate(accountingDay);
        assertEquals(2, lines.size());

        RoyaltyLine studioLine = lineFor(lines, "trk_1");
        assertEquals(110L, studioLine.getTotalStreams());
        assertEquals(100L, studioLine.getMonetizableStreams());
        assertEquals("0.4200", studioLine.grossAmount().toPlainString());
        assertEquals("0.2730", studioLine.artistAmount().toPlainString());

        RoyaltyLine freeLine = lineFor(lines, "trk_2");
        assertEquals(40L, freeLine.getMonetizableStreams());
        assertEquals("0.0000", freeLine.artistAmount().toPlainString());
    }

    @Test
    public void writesStatementFile() throws Exception {
        List<RoyaltyLine> lines = new RoyaltyCalculator(repository).calculate(accountingDay);
        File statement = new RoyaltyStatementWriter(temporaryFolder.getRoot()).write(accountingDay, lines);

        assertEquals("royalty-statement-2018-09-14.psv", statement.getName());
        List<String> rows = FileUtils.readLines(statement, "UTF-8");
        assertEquals(4, rows.size());
        assertTrue(rows.get(0).startsWith("H|2018-09-14|2|"));
        assertTrue(rows.get(1).startsWith("D|nightcoder|trk_1|Neon Drive|STUDIO|100|110|"));
        assertEquals("T|140", rows.get(3));
    }

    @Test
    public void statementTitlesAreDelimiterSafe() throws Exception {
        repository.saveTrack(track("trk_3", "A|B|C", "nightcoder", LicenseTier.CREATOR));
        repository.playEvents().saveAll(java.util.Collections.singletonList(
                PlayEventEntity.fromDomain(new PlayEvent("trk_3", 60, true, accountingDay))));

        List<RoyaltyLine> lines = new RoyaltyCalculator(repository).calculate(accountingDay);
        File statement = new RoyaltyStatementWriter(temporaryFolder.getRoot()).write(accountingDay, lines);
        assertTrue(FileUtils.readFileToString(statement, "UTF-8").contains("|A/B/C|"));
    }

    @Test
    public void rollupAppliesCountsToTracks() {
        int updated = new PlayCountRollupJob().rollUp(repository, accountingDay);
        assertEquals(2, updated);
        assertEquals(100L, repository.findTrack("trk_1").getPlayCount());
        assertEquals(40L, repository.findTrack("trk_2").getPlayCount());
    }

    @Test
    public void purgesStatementsPastRetention() throws Exception {
        RoyaltyStatementWriter writer = new RoyaltyStatementWriter(temporaryFolder.getRoot());
        File statement = writer.write(accountingDay, new ArrayList<RoyaltyLine>());
        assertTrue(statement.setLastModified(LegacyDates.parsePartnerTimestamp("20100101T000000Z").getTime()));
        assertEquals(1, writer.purgeOlderThan(new Date()));
    }

    private static RoyaltyLine lineFor(List<RoyaltyLine> lines, String trackPublicId) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).getTrackPublicId().equals(trackPublicId)) {
                return lines.get(i);
            }
        }
        throw new IllegalArgumentException("no line for " + trackPublicId);
    }

    private static Track track(String publicId, String title, String artistHandle, LicenseTier tier) {
        Track track = new Track();
        track.setPublicId(publicId);
        track.setTitle(title);
        track.setArtist(new Artist(artistHandle, artistHandle, tier));
        track.setPrompt(new Prompt("synthwave"));
        track.setDurationSeconds(180);
        track.setSampleRate(44100);
        track.setFingerprint("fp-" + publicId);
        track.setLicenseTier(tier);
        track.setCreatedAt(new Date());
        return track;
    }
}
