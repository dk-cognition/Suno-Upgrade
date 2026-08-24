package ai.suno.studio.persistence.dao;

import java.util.Date;
import java.util.List;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<GenerationJobEntity> query = cb.createQuery(GenerationJobEntity.class);
            Root<GenerationJobEntity> root = query.from(GenerationJobEntity.class);
            query.select(root).where(cb.equal(root.get("jobId"), jobId));
            List<GenerationJobEntity> results = session.createQuery(query).setMaxResults(1).getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            session.close();
        }
    }

    public List<GenerationJobEntity> findByStatus(JobStatus status, int limit) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<GenerationJobEntity> query = cb.createQuery(GenerationJobEntity.class);
            Root<GenerationJobEntity> root = query.from(GenerationJobEntity.class);
            query.select(root)
                    .where(cb.equal(root.get("status"), status))
                    .orderBy(cb.asc(root.get("submittedAt")));
            return session.createQuery(query).setMaxResults(limit).getResultList();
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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<GenerationJobEntity> query = cb.createQuery(GenerationJobEntity.class);
            Root<GenerationJobEntity> root = query.from(GenerationJobEntity.class);
            query.select(root)
                    .where(cb.equal(root.get("status"), JobStatus.QUEUED))
                    .orderBy(cb.asc(root.get("submittedAt")));
            List<GenerationJobEntity> results = session.createQuery(query)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .setMaxResults(1)
                    .getResultList();
            GenerationJobEntity job = results.isEmpty() ? null : results.get(0);
            if (job == null) {
                tx.commit();
                return null;
            }
            job.setStatus(JobStatus.RENDERING);
            job.setStartedAt(new Date());
            session.merge(job);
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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<GenerationJobEntity> query = cb.createQuery(GenerationJobEntity.class);
            Root<GenerationJobEntity> root = query.from(GenerationJobEntity.class);
            query.select(root).where(root.get("status").in(JobStatus.RENDERING, JobStatus.MASTERING),
                    cb.lessThan(root.get("startedAt"), cutoff));
            return session.createQuery(query).getResultList();
        } finally {
            session.close();
        }
    }

    public void markFailed(String jobId, String reason) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<GenerationJobEntity> query = cb.createQuery(GenerationJobEntity.class);
            Root<GenerationJobEntity> root = query.from(GenerationJobEntity.class);
            query.select(root).where(cb.equal(root.get("jobId"), jobId));
            List<GenerationJobEntity> results = session.createQuery(query)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                    .setMaxResults(1)
                    .getResultList();
            GenerationJobEntity job = results.isEmpty() ? null : results.get(0);
            if (job == null) {
                throw new IllegalArgumentException("no such job: " + jobId);
            }
            job.setStatus(JobStatus.FAILED);
            job.setFailureReason(reason);
            job.setFinishedAt(new Date());
            session.merge(job);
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
            return session.createQuery(query).getSingleResult().longValue();
        } finally {
            session.close();
        }
    }
}
