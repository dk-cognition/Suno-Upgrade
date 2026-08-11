package ai.suno.studio.persistence.dao;

import java.util.List;

import org.hibernate.Criteria;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.criterion.Order;
import org.hibernate.criterion.Restrictions;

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
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("handle", handle));
            return unique(criteria);
        } finally {
            session.close();
        }
    }

    public List<ArtistEntity> findByTier(LicenseTier tier) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.eq("licenseTier", tier));
            criteria.add(Restrictions.eq("suspended", Boolean.FALSE));
            criteria.addOrder(Order.asc("handle"));
            return list(criteria);
        } finally {
            session.close();
        }
    }

    /** Artists on a paid plan, used by the royalty run. */
    public List<ArtistEntity> findMonetizedArtists() {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.ne("licenseTier", LicenseTier.FREE));
            criteria.add(Restrictions.eq("suspended", Boolean.FALSE));
            criteria.addOrder(Order.asc("id"));
            return list(criteria);
        } finally {
            session.close();
        }
    }

    public List<ArtistEntity> searchByDisplayName(String fragment) {
        Session session = openSession();
        try {
            Criteria criteria = criteria(session);
            criteria.add(Restrictions.ilike("displayName", "%" + fragment + "%"));
            criteria.setMaxResults(50);
            return list(criteria);
        } finally {
            session.close();
        }
    }
}
