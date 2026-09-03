package ai.suno.studio.persistence.dao;

import java.io.Serializable;
import java.util.List;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import org.apache.log4j.Logger;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

/**
 * Shared Hibernate plumbing: session/transaction handling and the common
 * find/save/delete operations.
 *
 * <p>Subclasses build queries with the JPA {@link CriteriaQuery} API.</p>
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

    /** A {@code select e from Entity e} query with its root and builder. */
    protected final class EntityQuery {
        public final CriteriaBuilder cb;
        public final CriteriaQuery<T> query;
        public final Root<T> root;

        EntityQuery(Session session) {
            this.cb = session.getCriteriaBuilder();
            this.query = cb.createQuery(entityClass);
            this.root = query.from(entityClass);
            query.select(root);
        }
    }

    protected EntityQuery entityQuery(Session session) {
        return new EntityQuery(session);
    }

    protected List<T> list(Session session, CriteriaQuery<T> query) {
        return session.createQuery(query).getResultList();
    }

    protected List<T> list(Session session, CriteriaQuery<T> query, int maxResults) {
        return session.createQuery(query).setMaxResults(maxResults).getResultList();
    }

    protected T unique(Session session, CriteriaQuery<T> query) {
        return session.createQuery(query).uniqueResult();
    }

    protected T first(Session session, CriteriaQuery<T> query) {
        List<T> results = list(session, query, 1);
        return results.isEmpty() ? null : results.get(0);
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
            return list(session, entityQuery(session).query);
        } finally {
            session.close();
        }
    }

    public T save(T entity) {
        Session session = openSession();
        Transaction tx = null;
        try {
            tx = session.beginTransaction();
            T saved = session.merge(entity);
            tx.commit();
            return saved;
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
            session.remove(session.contains(entity) ? entity : session.merge(entity));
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
            Long result = session.createQuery(query).uniqueResult();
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
