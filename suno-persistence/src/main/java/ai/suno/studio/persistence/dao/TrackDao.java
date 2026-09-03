package ai.suno.studio.persistence.dao;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import jakarta.persistence.criteria.Join;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.query.MutationQuery;

import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.entity.ArtistEntity;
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
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.equal(q.root.get("publicId"), publicId));
            return unique(session, q.query);
        } finally {
            session.close();
        }
    }

    public TrackEntity findByFingerprint(String fingerprint) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.equal(q.root.get("fingerprint"), fingerprint));
            return first(session, q.query);
        } finally {
            session.close();
        }
    }

    public List<TrackEntity> findByArtistHandle(String handle) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            Join<TrackEntity, ArtistEntity> artist = q.root.join("artist");
            q.query.where(q.cb.equal(artist.get("handle"), handle));
            q.query.orderBy(q.cb.desc(q.root.get("createdAt")));
            return list(session, q.query);
        } finally {
            session.close();
        }
    }

    /** Most played tracks in the given window, newest first on ties. */
    public List<TrackEntity> findTrending(Date since, int limit) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.greaterThanOrEqualTo(q.root.<Date>get("createdAt"), since));
            q.query.orderBy(
                    q.cb.desc(q.root.get("playCount")),
                    q.cb.desc(q.root.get("createdAt")));
            return list(session, q.query, limit);
        } finally {
            session.close();
        }
    }

    public List<TrackEntity> searchByStyleTag(String tag) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.like(
                    q.cb.lower(q.root.get("styleTags")),
                    "%" + tag.toLowerCase() + "%"));
            q.query.orderBy(q.cb.desc(q.root.get("playCount")));
            return list(session, q.query, 100);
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
            MutationQuery query = session.createMutationQuery(
                    "update TrackEntity t set t.playCount = t.playCount + :delta where t.publicId = :publicId");
            query.setParameter("delta", delta);
            query.setParameter("publicId", publicId);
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
