package ai.suno.studio.batch.job;

import java.io.File;
import java.util.Date;
import java.util.List;

import org.apache.log4j.Logger;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

import ai.suno.studio.batch.royalty.RoyaltyCalculator;
import ai.suno.studio.batch.royalty.RoyaltyStatementWriter;
import ai.suno.studio.common.config.PlatformSettings;
import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.RoyaltyLine;
import ai.suno.studio.generation.royalty.RoyaltyReportingSoapClient;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.HibernateSessionFactory;

/**
 * Nightly royalty run: aggregates yesterday's plays, writes the statement file
 * and submits it to the collecting society.
 *
 * <p>Scheduled at 02:15 UTC so it runs after the play-count rollup. The job is
 * marked {@link DisallowConcurrentExecution} because the partner rejects
 * duplicate statements for the same accounting day.</p>
 */
@DisallowConcurrentExecution
public class RoyaltyStatementJob implements Job {

    private static final Logger LOG = Logger.getLogger(RoyaltyStatementJob.class);

    public static final String OUTPUT_DIRECTORY_KEY = "outputDirectory";
    public static final String SUBMIT_KEY = "submitToPartner";

    public void execute(JobExecutionContext context) throws JobExecutionException {
        JobDataMap data = context.getMergedJobDataMap();
        File outputDirectory = new File(data.getString(OUTPUT_DIRECTORY_KEY) == null
                ? "/var/suno/royalties"
                : data.getString(OUTPUT_DIRECTORY_KEY));
        boolean submit = data.containsKey(SUBMIT_KEY) && data.getBoolean(SUBMIT_KEY);

        Date accountingDay = yesterday();
        try {
            CatalogRepository repository = new CatalogRepository(HibernateSessionFactory.get());
            List<RoyaltyLine> lines = new RoyaltyCalculator(repository).calculate(accountingDay);
            File statement = new RoyaltyStatementWriter(outputDirectory).write(accountingDay, lines);
            LOG.info("royalty statement for " + LegacyDates.formatReportDate(accountingDay)
                    + " written to " + statement.getAbsolutePath()
                    + " total=" + RoyaltyCalculator.totalArtistAmount(lines).toPlainString());

            if (submit) {
                String endpoint = PlatformSettings.get()
                        .getString("suno.royalty.partnerEndpoint", null);
                String acknowledgement = new RoyaltyReportingSoapClient(endpoint)
                        .submit(accountingDay, lines);
                context.setResult(acknowledgement);
            }
        } catch (RuntimeException e) {
            LOG.error("royalty run failed for " + LegacyDates.formatReportDate(accountingDay), e);
            throw new JobExecutionException(e, false);
        }
    }

    static Date yesterday() {
        return new DateTime(DateTimeZone.UTC).minusDays(1).toDate();
    }
}
