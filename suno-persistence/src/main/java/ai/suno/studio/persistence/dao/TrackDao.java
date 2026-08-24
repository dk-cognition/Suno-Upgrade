package ai.suno.studio.persistence.dao;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;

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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<TrackEntity> query = cb.createQuery(TrackEntity.class);
            Root<TrackEntity> root = query.from(TrackEntity.class);
            query.select(root).where(cb.equal(root.get("publicId"), publicId));
            List<TrackEntity> results = session.createQuery(query).setMaxResults(1).getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            session.close();
        }
    }

    public TrackEntity findByFingerprint(String fingerprint) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<TrackEntity> query = cb.createQuery(TrackEntity.class);
            Root<TrackEntity> root = query.from(TrackEntity.class);
            query.select(root).where(cb.equal(root.get("fingerprint"), fingerprint));
            List<TrackEntity> results = session.createQuery(query).setMaxResults(1).getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            session.close();
        }
    }

    public List<TrackEntity> findByArtistHandle(String handle) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<TrackEntity> query = cb.createQuery(TrackEntity.class);
            Root<TrackEntity> root = query.from(TrackEntity.class);
            Join<Object, Object> artist = root.join("artist");
            query.select(root).where(cb.equal(artist.get("handle"), handle))
                    .orderBy(cb.desc(root.get("createdAt")));
            return session.createQuery(query).getResultList();
        } finally {
            session.close();
        }
    }

    /** Most played tracks in the given window, newest first on ties. */
    public List<TrackEntity> findTrending(Date since, int limit) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<TrackEntity> query = cb.createQuery(TrackEntity.class);
            Root<TrackEntity> root = query.from(TrackEntity.class);
            query.select(root).where(cb.greaterThanOrEqualTo(root.get("createdAt"), since))
                    .orderBy(cb.desc(root.get("playCount")), cb.desc(root.get("createdAt")));
            return session.createQuery(query).setMaxResults(limit).getResultList();
        } finally {
            session.close();
        }
    }

    public List<TrackEntity> searchByStyleTag(String tag) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<TrackEntity> query = cb.createQuery(TrackEntity.class);
            Root<TrackEntity> root = query.from(TrackEntity.class);
            query.select(root).where(cb.like(cb.lower(root.get("styleTags")),
                    "%" + tag.toLowerCase() + "%"))
                    .orderBy(cb.desc(root.get("playCount")));
            return session.createQuery(query).setMaxResults(100).getResultList();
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
            int updated = session.createMutationQuery(
                    "update TrackEntity t set t.playCount = t.playCount + :delta where t.publicId = :publicId")
                    .setParameter("delta", delta)
                    .setParameter("publicId", publicId)
                    .executeUpdate();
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
