package ai.suno.studio.persistence.dao;

import java.util.List;
import java.util.Locale;

import org.hibernate.Session;
import org.hibernate.SessionFactory;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<ArtistEntity> query = cb.createQuery(ArtistEntity.class);
            Root<ArtistEntity> root = query.from(ArtistEntity.class);
            query.select(root).where(cb.equal(root.get("handle"), handle));
            List<ArtistEntity> results = session.createQuery(query).setMaxResults(1).getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            session.close();
        }
    }

    public List<ArtistEntity> findByTier(LicenseTier tier) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<ArtistEntity> query = cb.createQuery(ArtistEntity.class);
            Root<ArtistEntity> root = query.from(ArtistEntity.class);
            query.select(root)
                    .where(cb.equal(root.get("licenseTier"), tier),
                            cb.equal(root.get("suspended"), Boolean.FALSE))
                    .orderBy(cb.asc(root.get("handle")));
            return session.createQuery(query).getResultList();
        } finally {
            session.close();
        }
    }

    /** Artists on a paid plan, used by the royalty run. */
    public List<ArtistEntity> findMonetizedArtists() {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<ArtistEntity> query = cb.createQuery(ArtistEntity.class);
            Root<ArtistEntity> root = query.from(ArtistEntity.class);
            query.select(root)
                    .where(cb.notEqual(root.get("licenseTier"), LicenseTier.FREE),
                            cb.equal(root.get("suspended"), Boolean.FALSE))
                    .orderBy(cb.asc(root.get("id")));
            return session.createQuery(query).getResultList();
        } finally {
            session.close();
        }
    }

    public List<ArtistEntity> searchByDisplayName(String fragment) {
        Session session = openSession();
        try {
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<ArtistEntity> query = cb.createQuery(ArtistEntity.class);
            Root<ArtistEntity> root = query.from(ArtistEntity.class);
            query.select(root).where(cb.like(cb.lower(root.get("displayName")),
                    "%" + fragment.toLowerCase(Locale.ROOT) + "%"));
            return session.createQuery(query).setMaxResults(50).getResultList();
        } finally {
            session.close();
        }
    }
}
