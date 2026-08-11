package ai.suno.studio.persistence.dao;

import java.util.Date;
import java.util.List;

import org.hibernate.Criteria;
import org.hibernate.LockOptions;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.criterion.Order;
import org.hibernate.criterion.Restrictions;

import ai.suno.studio.domain.JobStatus;
import ai.suno.studio.persistence.entity.GenerationJobEntity;

/**
 * The render queue. Workers claim jobs with a pessimistic lock so that two
 * workers never render the same job.
 */
public class GenerationJobDao extends BaseDao<GenerationJobEntity> {

    public GenerationJobDao(SessionFactory sessionFactory) {
        super(sessionFactory, GenerationJobEntity.class);
    }

    public GenerationJobEntity findByJobId(String jobId) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("jobId", jobId));
            return unique(criteria);
        } finally {
            session.close();
        }
    }

    public List<GenerationJobEntity> findByStatus(JobStatus status, int limit) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("status", status));
            criteria.addOrder(Order.asc("submittedAt"));
            criteria.setMaxResults(limit);
            return list(criteria);
        } finally {
            session.close();
        }
    }

    /**
     * Claims the oldest queued job for the given worker, or returns
     * {@code null} when the queue is empty.
     */
    public GenerationJobEntity claimNextQueued(String workerId) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("status", JobStatus.QUEUED));
            criteria.addOrder(Order.asc("submittedAt"));
            criteria.setMaxResults(1);
            GenerationJobEntity job = unique(criteria);
            if (job == null) {
                tx.commit();
                return null;
            }
            session.buildLockRequest(LockOptions.UPGRADE).lock(job);
            job.setStatus(JobStatus.RENDERING);
            job.setStartedAt(new Date());
            session.update(job);
            tx.commit();
            log.info("worker " + workerId + " claimed job " + job.getJobId());
            return job;
        } catch (RuntimeException e) {
            rollback(tx);
            throw e;
        } finally {
            session.close();
        }
    }

    /** Jobs stuck in a non-terminal state past the timeout, for the janitor. */
    public List<GenerationJobEntity> findStale(Date cutoff) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.in("status",
                    new JobStatus[] { JobStatus.RENDERING, JobStatus.MASTERING }));
            criteria.add(Restrictions.lt("startedAt", cutoff));
            return list(criteria);
        } finally {
            session.close();
        }
    }

    public void markFailed(String jobId, String reason) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("jobId", jobId));
            GenerationJobEntity job = unique(criteria);
            if (job == null) {
                throw new IllegalArgumentException("no such job: " + jobId);
            }
            session.buildLockRequest(LockOptions.UPGRADE).lock(job);
            job.setStatus(JobStatus.FAILED);
            job.setFailureReason(reason);
            job.setFinishedAt(new Date());
            session.update(job);
            tx.commit();
        } catch (RuntimeException e) {
            rollback(tx);
            throw e;
        } finally {
            session.close();
        }
    }

    public long countQueued() {
        Session session = openSession();
        try {
            Number count = (Number) criteria(session)
                    .add(Restrictions.eq("status", JobStatus.QUEUED))
                    .setProjection(org.hibernate.criterion.Projections.rowCount())
                    .uniqueResult();
            return count == null ? 0L : count.longValue();
        } finally {
            session.close();
        }
    }
}
