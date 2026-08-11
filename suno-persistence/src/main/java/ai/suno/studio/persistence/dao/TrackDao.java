package ai.suno.studio.persistence.dao;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.hibernate.Criteria;
import org.hibernate.Query;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.criterion.Order;
import org.hibernate.criterion.Restrictions;

import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.entity.TrackEntity;

/**
 * Queries over the {@code track} table, including the catalog listings that back
 * the public API.
 */
public class TrackDao extends BaseDao<TrackEntity> {

    public TrackDao(SessionFactory sessionFactory) {
        super(sessionFactory, TrackEntity.class);
    }

    public TrackEntity findByPublicId(String publicId) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("publicId", publicId));
            return unique(criteria);
        } finally {
            session.close();
        }
    }

    public TrackEntity findByFingerprint(String fingerprint) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("fingerprint", fingerprint));
            criteria.setMaxResults(1);
            return unique(criteria);
        } finally {
            session.close();
        }
    }

    public List<TrackEntity> findByArtistHandle(String handle) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.createAlias("artist", "a");
            criteria.add(Restrictions.eq("a.handle", handle));
            criteria.addOrder(Order.desc("createdAt"));
            return list(criteria);
        } finally {
            session.close();
        }
    }

    /** Most played tracks in the given window, newest first on ties. */
    public List<TrackEntity> findTrending(Date since, int limit) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.ge("createdAt", since));
            criteria.addOrder(Order.desc("playCount"));
            criteria.addOrder(Order.desc("createdAt"));
            criteria.setMaxResults(limit);
            return list(criteria);
        } finally {
            session.close();
        }
    }

    public List<TrackEntity> searchByStyleTag(String tag) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.ilike("styleTags", "%" + tag.toLowerCase() + "%"));
            criteria.addOrder(Order.desc("playCount"));
            criteria.setMaxResults(100);
            return list(criteria);
        } finally {
            session.close();
        }
    }

    /** Increments the denormalised play counter with an HQL bulk update. */
    public int incrementPlayCount(String publicId, long delta) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            Query query = session.createQuery(
                    "update TrackEntity t set t.playCount = t.playCount + :delta where t.publicId = :publicId");
            query.setLong("delta", delta);
            query.setString("publicId", publicId);
            int updated = query.executeUpdate();
            tx.commit();
            return updated;
        } catch (RuntimeException e) {
            rollback(tx);
            throw e;
        } finally {
            session.close();
        }
    }

    public List<Track> toDomain(List<TrackEntity> entities) {
        List<Track> tracks = new ArrayList<Track>();
        for (int i = 0; i < entities.size(); i++) {
            tracks.add(entities.get(i).toDomain());
        }
        return tracks;
    }
}
