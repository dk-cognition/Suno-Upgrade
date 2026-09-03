package ai.suno.studio.persistence.dao;

import java.util.Date;
import java.util.List;

import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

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
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.equal(q.root.get("jobId"), jobId));
            return unique(session, q.query);
        } finally {
            session.close();
        }
    }

    public List<GenerationJobEntity> findByStatus(JobStatus status, int limit) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.equal(q.root.get("status"), status));
            q.query.orderBy(q.cb.asc(q.root.get("submittedAt")));
            return list(session, q.query, limit);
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
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.equal(q.root.get("status"), JobStatus.QUEUED));
            q.query.orderBy(q.cb.asc(q.root.get("submittedAt")));
            List<GenerationJobEntity> candidates = session.createQuery(q.query)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .setMaxResults(1)
                    .getResultList();
            if (candidates.isEmpty()) {
                tx.commit();
                return null;
            }
            GenerationJobEntity job = candidates.get(0);
            job.setStatus(JobStatus.RENDERING);
            job.setStartedAt(new Date());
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
            EntityQuery q = entityQuery(session);
            q.query.where(
                    q.root.get("status").in(JobStatus.RENDERING, JobStatus.MASTERING),
                    q.cb.lessThan(q.root.<Date>get("startedAt"), cutoff));
            return list(session, q.query);
        } finally {
            session.close();
        }
    }

    public void markFailed(String jobId, String reason) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.equal(q.root.get("jobId"), jobId));
            GenerationJobEntity job = session.createQuery(q.query)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .uniqueResult();
            if (job == null) {
                throw new IllegalArgumentException("no such job: " + jobId);
            }
            job.setStatus(JobStatus.FAILED);
            job.setFailureReason(reason);
            job.setFinishedAt(new Date());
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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<Long> query = cb.createQuery(Long.class);
            Root<GenerationJobEntity> root = query.from(GenerationJobEntity.class);
            query.select(cb.count(root)).where(cb.equal(root.get("status"), JobStatus.QUEUED));
            Long count = session.createQuery(query).uniqueResult();
            return count == null ? 0L : count.longValue();
        } finally {
            session.close();
        }
    }
}
