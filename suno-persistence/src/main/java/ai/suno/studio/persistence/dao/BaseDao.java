package ai.suno.studio.persistence.dao;

import java.io.Serializable;
import java.util.List;

import org.apache.log4j.Logger;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

/**
 * Shared Hibernate plumbing: session/transaction handling and the common
 * find/save/delete operations.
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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<T> query = cb.createQuery(entityClass);
            Root<T> root = query.from(entityClass);
            query.select(root);
            return session.createQuery(query).getResultList();
        } finally {
            session.close();
        }
    }

    public T save(T entity) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            T merged = session.merge(entity);
            tx.commit();
            return merged;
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
            T managed = session.contains(entity) ? entity : session.merge(entity);
            session.remove(managed);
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
            CriteriaBuilder cb = session.getCriteriaBuilder();
            CriteriaQuery<Long> query = cb.createQuery(Long.class);
            query.select(cb.count(query.from(entityClass)));
            return session.createQuery(query).getSingleResult().longValue();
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
