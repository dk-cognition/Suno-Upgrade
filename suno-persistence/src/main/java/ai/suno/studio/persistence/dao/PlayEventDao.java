package ai.suno.studio.persistence.dao;

import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;

import org.hibernate.Criteria;
import org.hibernate.Query;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.criterion.Order;
import org.hibernate.criterion.Restrictions;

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
                session.save(it.next());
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
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.ge("playedAt", from));
            criteria.add(Restrictions.lt("playedAt", to));
            criteria.addOrder(Order.asc("playedAt"));
            return list(criteria);
        } finally {
            session.close();
        }
    }

    public List<PlayEventEntity> findForTrack(String trackPublicId, Date from, Date to) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("trackPublicId", trackPublicId));
            criteria.add(Restrictions.ge("playedAt", from));
            criteria.add(Restrictions.lt("playedAt", to));
            return list(criteria);
        } finally {
            session.close();
        }
    }

    /**
     * Monetizable stream counts per track for a day, as
     * {@code [trackPublicId, count]} rows.
     */
    @SuppressWarnings("unchecked")
    public List<Object[]> countMonetizableByTrack(Date from, Date to) {
        Session session = openSession();
        try {
            Query query = session.createQuery(
                    "select e.trackPublicId, count(*) from PlayEventEntity e "
                            + "where e.playedAt >= :from and e.playedAt < :to "
                            + "and e.subscriberStream = true and e.secondsPlayed >= 30 "
                            + "group by e.trackPublicId order by count(*) desc");
            query.setTimestamp("from", from);
            query.setTimestamp("to", to);
            List<Object[]> rows = query.list();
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
            Query query = session.createQuery("delete from PlayEventEntity e where e.playedAt < :cutoff");
            query.setTimestamp("cutoff", cutoff);
            int deleted = query.executeUpdate();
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
