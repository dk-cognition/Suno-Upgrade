package ai.suno.studio.persistence.dao;

import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import ai.suno.studio.persistence.entity.PlayEventEntity;

/**
 * Play events, written by the streaming edge and read by the nightly rollups.
 */
public class PlayEventDao extends BaseDao<PlayEventEntity> {

    public PlayEventDao(SessionFactory sessionFactory) {
        super(sessionFactory, PlayEventEntity.class);
    }

    /** Batch insert used by the edge ingest endpoint. */
    public int saveAll(List<PlayEventEntity> events) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            int inserted = 0;
            Iterator<PlayEventEntity> it = events.iterator();
            while (it.hasNext()) {
                session.persist(it.next());
                inserted++;
                if (inserted % 50 == 0) {
                    session.flush();
                    session.clear();
                }
            }
            tx.commit();
            return inserted;
        } catch (RuntimeException e) {
            rollback(tx);
            throw e;
        } finally {
            session.close();
        }
    }

    public List<PlayEventEntity> findForDay(Date from, Date to) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<PlayEventEntity> query = cb.createQuery(PlayEventEntity.class);
            Root<PlayEventEntity> root = query.from(PlayEventEntity.class);
            query.select(root)
                    .where(cb.greaterThanOrEqualTo(root.get("playedAt"), from),
                            cb.lessThan(root.get("playedAt"), to))
                    .orderBy(cb.asc(root.get("playedAt")));
            return session.createQuery(query).getResultList();
        } finally {
            session.close();
        }
    }

    public List<PlayEventEntity> findForTrack(String trackPublicId, Date from, Date to) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<PlayEventEntity> query = cb.createQuery(PlayEventEntity.class);
            Root<PlayEventEntity> root = query.from(PlayEventEntity.class);
            query.select(root).where(cb.equal(root.get("trackPublicId"), trackPublicId),
                    cb.greaterThanOrEqualTo(root.get("playedAt"), from),
                    cb.lessThan(root.get("playedAt"), to));
            return session.createQuery(query).getResultList();
        } finally {
            session.close();
        }
    }

    /**
     * Monetizable stream counts per track for a day, as
     * {@code [trackPublicId, count]} rows.
     */
    public List<Object[]> countMonetizableByTrack(Date from, Date to) {
        Session session = openSession();
        try {
            TypedQuery<Object[]> query = session.createQuery(
                    "select e.trackPublicId, count(*) from PlayEventEntity e "
                            + "where e.playedAt >= :from and e.playedAt < :to "
                            + "and e.subscriberStream = true and e.secondsPlayed >= 30 "
                            + "group by e.trackPublicId order by count(*) desc", Object[].class);
            query.setParameter("from", from);
            query.setParameter("to", to);
            List<Object[]> rows = query.getResultList();
            return rows == null ? new ArrayList<Object[]>() : rows;
        } finally {
            session.close();
        }
    }

    /** Deletes events older than the retention window. */
    public int purgeBefore(Date cutoff) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            int deleted = session.createMutationQuery(
                    "delete from PlayEventEntity e where e.playedAt < :cutoff")
                    .setParameter("cutoff", cutoff)
                    .executeUpdate();
            tx.commit();
            log.info("purged " + deleted + " play events older than " + cutoff);
            return deleted;
        } catch (RuntimeException e) {
            rollback(tx);
            throw e;
        } finally {
            session.close();
        }
    }
}
