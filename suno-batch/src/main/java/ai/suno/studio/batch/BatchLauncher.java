package ai.suno.studio.batch;

import org.apache.log4j.Logger;
import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.impl.StdSchedulerFactory;

import ai.suno.studio.batch.job.PlayCountRollupJob;
import ai.suno.studio.batch.job.RoyaltyStatementJob;
import ai.suno.studio.batch.job.StaleRenderJanitor;
import ai.suno.studio.common.config.PlatformSettings;

/**
 * Entry point of the batch tier.
 *
 * <p>Starts a Quartz scheduler with the three recurring jobs. Exactly one batch
 * node runs per environment; the scheduler is configured with a RAM job store, so
 * a restart re-registers the triggers from this class.</p>
 *
 * <pre>
 *   01:30 UTC  play count rollup
 *   02:15 UTC  royalty statement
 *   every 10m  stale render janitor
 * </pre>
 */
public final class BatchLauncher {

    private static final Logger LOG = Logger.getLogger(BatchLauncher.class);

    public static final String GROUP = "suno-nightly";

    private BatchLauncher() {
    }

    public static void main(String[] args) throws SchedulerException {
        Scheduler scheduler = StdSchedulerFactory.getDefaultScheduler();
        schedule(scheduler);
        scheduler.start();
        LOG.info("batch scheduler started with " + scheduler.getJobKeys(
                org.quartz.impl.matchers.GroupMatcher.jobGroupEquals(GROUP)).size() + " jobs");
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            public void run() {
                try {
                    LOG.info("shutting the batch scheduler down");
                    StdSchedulerFactory.getDefaultScheduler().shutdown(true);
                } catch (SchedulerException e) {
                    LOG.error("cannot shut the scheduler down cleanly", e);
                }
            }
        }));
    }

    static void schedule(Scheduler scheduler) throws SchedulerException {
        String royaltyDirectory = PlatformSettings.get()
                .getString("suno.royalty.outputDirectory", "/var/suno/royalties");

        JobDetail rollup = JobBuilder.newJob(PlayCountRollupJob.class)
                .withIdentity("play-count-rollup", GROUP)
                .build();
        scheduler.scheduleJob(rollup, cron("play-count-rollup-trigger", "0 30 1 * * ?"));

        JobDetail royalties = JobBuilder.newJob(RoyaltyStatementJob.class)
                .withIdentity("royalty-statement", GROUP)
                .usingJobData(RoyaltyStatementJob.OUTPUT_DIRECTORY_KEY, royaltyDirectory)
                .usingJobData(RoyaltyStatementJob.SUBMIT_KEY, Boolean.TRUE.toString())
                .build();
        scheduler.scheduleJob(royalties, cron("royalty-statement-trigger", "0 15 2 * * ?"));

        JobDetail janitor = JobBuilder.newJob(StaleRenderJanitor.class)
                .withIdentity("stale-render-janitor", GROUP)
                .build();
        scheduler.scheduleJob(janitor, cron("stale-render-janitor-trigger", "0 0/10 * * * ?"));
    }

    private static Trigger cron(String name, String expression) {
        return TriggerBuilder.newTrigger()
                .withIdentity(name, GROUP)
                .withSchedule(CronScheduleBuilder.cronSchedule(expression)
                        .inTimeZone(java.util.TimeZone.getTimeZone("UTC")))
                .build();
    }
}
