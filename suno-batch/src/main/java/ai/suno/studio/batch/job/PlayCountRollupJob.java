package ai.suno.studio.batch.job;

import java.util.Date;
import java.util.List;

import org.apache.log4j.Logger;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.HibernateSessionFactory;

/**
 * Folds yesterday's play events into the denormalised {@code track.play_count}
 * column and purges events past the 90 day retention window.
 */
@DisallowConcurrentExecution
public class PlayCountRollupJob implements Job {

    private static final Logger LOG = Logger.getLogger(PlayCountRollupJob.class);

    public static final int RETENTION_DAYS = 90;

    public void execute(JobExecutionContext context) throws JobExecutionException {
        try {
            CatalogRepository repository = new CatalogRepository(HibernateSessionFactory.get());
            int updated = rollUp(repository, RoyaltyStatementJob.yesterday());
            int purged = repository.playEvents().purgeBefore(retentionCutoff());
            LOG.info("play count rollup updated " + updated + " tracks and purged " + purged + " events");
            context.setResult(Integer.valueOf(updated));
        } catch (RuntimeException e) {
            throw new JobExecutionException(e, false);
        }
    }

    /** Applies the per-track counts for a single accounting day. */
    public int rollUp(CatalogRepository repository, Date accountingDay) {
        Date[] window = LegacyDates.royaltyWindow(accountingDay);
        List<Object[]> rows = repository.playEvents().countMonetizableByTrack(window[0], window[1]);
        int updated = 0;
        for (int i = 0; i < rows.size(); i++) {
            String trackPublicId = (String) rows.get(i)[0];
            long count = ((Number) rows.get(i)[1]).longValue();
            updated += repository.tracks().incrementPlayCount(trackPublicId, count);
        }
        return updated;
    }

    static Date retentionCutoff() {
        return new DateTime(DateTimeZone.UTC).minusDays(RETENTION_DAYS).toDate();
    }
}
