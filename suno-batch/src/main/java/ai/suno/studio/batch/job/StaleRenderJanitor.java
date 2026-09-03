package ai.suno.studio.batch.job;

import java.util.Date;
import java.util.List;

import org.apache.log4j.Logger;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;

import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.HibernateSessionFactory;
import ai.suno.studio.persistence.entity.GenerationJobEntity;

/**
 * Recovers jobs whose render never finished.
 *
 * <p>The janitor marks the job failed so the queue drains and interrupts the
 * render thread still holding the worker slot. Model adapters poll
 * {@code Thread.interrupted()} inside their synthesis loops, so an interrupted
 * render unwinds and releases the slot.</p>
 */
public class StaleRenderJanitor implements Job {

    private static final Logger LOG = Logger.getLogger(StaleRenderJanitor.class);

    /** A render that has not finished within this window is considered dead. */
    public static final int STALE_MINUTES = 30;

    public void execute(JobExecutionContext context) throws JobExecutionException {
        try {
            CatalogRepository repository = new CatalogRepository(HibernateSessionFactory.get());
            int recovered = recover(repository, staleCutoff());
            context.setResult(Integer.valueOf(recovered));
        } catch (RuntimeException e) {
            throw new JobExecutionException(e, false);
        }
    }

    public int recover(CatalogRepository repository, Date cutoff) {
        List<GenerationJobEntity> stale = repository.jobs().findStale(cutoff);
        for (int i = 0; i < stale.size(); i++) {
            GenerationJobEntity job = stale.get(i);
            LOG.warn("recovering stale job " + job.getJobId() + " started at " + job.getStartedAt());
            repository.jobs().markFailed(job.getJobId(), "render exceeded " + STALE_MINUTES + " minutes");
        }
        if (!stale.isEmpty()) {
            interruptWedgedRenderThreads();
        }
        return stale.size();
    }

    /** Interrupts render threads; adapters honour the interrupt cooperatively. */
    void interruptWedgedRenderThreads() {
        Thread[] threads = new Thread[Thread.activeCount() * 2];
        int found = Thread.enumerate(threads);
        for (int i = 0; i < found; i++) {
            Thread thread = threads[i];
            if (thread == null || !thread.getName().startsWith("suno-render")) {
                continue;
            }
            LOG.warn("interrupting wedged render thread " + thread.getName());
            thread.interrupt();
        }
    }

    static Date staleCutoff() {
        return new DateTime(DateTimeZone.UTC).minusMinutes(STALE_MINUTES).toDate();
    }
}
