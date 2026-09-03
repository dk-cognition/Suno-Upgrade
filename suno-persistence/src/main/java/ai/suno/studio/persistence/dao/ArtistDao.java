package ai.suno.studio.persistence.dao;

import java.util.List;

import org.hibernate.Session;
import org.hibernate.SessionFactory;

import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.persistence.entity.ArtistEntity;

/**
 * Queries over the {@code artist} table.
 */
public class ArtistDao extends BaseDao<ArtistEntity> {

    public ArtistDao(SessionFactory sessionFactory) {
        super(sessionFactory, ArtistEntity.class);
    }

    public ArtistEntity findByHandle(String handle) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.equal(q.root.get("handle"), handle));
            return unique(session, q.query);
        } finally {
            session.close();
        }
    }

    public List<ArtistEntity> findByTier(LicenseTier tier) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(
                    q.cb.equal(q.root.get("licenseTier"), tier),
                    q.cb.equal(q.root.get("suspended"), Boolean.FALSE));
            q.query.orderBy(q.cb.asc(q.root.get("handle")));
            return list(session, q.query);
        } finally {
            session.close();
        }
    }

    /** Artists on a paid plan, used by the royalty run. */
    public List<ArtistEntity> findMonetizedArtists() {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(
                    q.cb.notEqual(q.root.get("licenseTier"), LicenseTier.FREE),
                    q.cb.equal(q.root.get("suspended"), Boolean.FALSE));
            q.query.orderBy(q.cb.asc(q.root.get("id")));
            return list(session, q.query);
        } finally {
            session.close();
        }
    }

    public List<ArtistEntity> searchByDisplayName(String fragment) {
        Session session = openSession();
        try {
            EntityQuery q = entityQuery(session);
            q.query.where(q.cb.like(
                    q.cb.lower(q.root.get("displayName")),
                    "%" + fragment.toLowerCase() + "%"));
            return list(session, q.query, 50);
        } finally {
            session.close();
        }
    }
}
