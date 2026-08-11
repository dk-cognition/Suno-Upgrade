package ai.suno.studio.persistence.dao;

import java.io.Serializable;
import java.util.List;

import org.apache.log4j.Logger;
import org.hibernate.Criteria;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

/**
 * Shared Hibernate plumbing: session/transaction handling and the common
 * find/save/delete operations.
 *
 * <p>Subclasses build queries with the classic {@link Criteria} API, which the
 * whole persistence layer is written against.</p>
 *
 * @param <T> entity type
 */
public abstract class BaseDao<T> {

    protected final Logger log = Logger.getLogger(getClass());

    private final SessionFactory sessionFactory;
    private final Class<T> entityClass;

    protected BaseDao(SessionFactory sessionFactory, Class<T> entityClass) {
        this.sessionFactory = sessionFactory;
        this.entityClass = entityClass;
    }

    protected Session openSession() {
        return sessionFactory.openSession();
    }

    protected Criteria criteria(Session session) {
        return session.createCriteria(entityClass);
    }

    @SuppressWarnings("unchecked")
    protected List<T> list(Criteria criteria) {
        return criteria.list();
    }

    @SuppressWarnings("unchecked")
    protected T unique(Criteria criteria) {
        return (T) criteria.uniqueResult();
    }

    public T findById(Serializable id) {
        Session session = openSession();
        try {
            return session.get(entityClass, id);
        } finally {
            session.close();
        }
    }

    public List<T> findAll() {
        Session session = openSession();
        try {
            return list(criteria(session));
        } finally {
            session.close();
        }
    }

    public T save(T entity) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            session.saveOrUpdate(entity);
            tx.commit();
            return entity;
        } catch (RuntimeException e) {
            rollback(tx);
            log.error("cannot save " + entityClass.getSimpleName(), e);
            throw e;
        } finally {
            session.close();
        }
    }

    public void delete(T entity) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            session.delete(entity);
            tx.commit();
        } catch (RuntimeException e) {
            rollback(tx);
            throw e;
        } finally {
            session.close();
        }
    }

    public long count() {
        Session session = openSession();
        try {
            Number result = (Number) criteria(session)
                    .setProjection(org.hibernate.criterion.Projections.rowCount())
                    .uniqueResult();
            return result == null ? 0L : result.longValue();
        } finally {
            session.close();
        }
    }

    protected void rollback(Transaction tx) {
        if (tx != null && tx.isActive()) {
            try {
                tx.rollback();
            } catch (RuntimeException e) {
                log.warn("rollback failed", e);
            }
        }
    }
}
