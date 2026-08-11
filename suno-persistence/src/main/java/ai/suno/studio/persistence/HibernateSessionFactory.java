package ai.suno.studio.persistence;

import java.util.Properties;

import org.apache.log4j.Logger;
import org.hibernate.SessionFactory;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.Configuration;
import org.hibernate.service.ServiceRegistry;

import ai.suno.studio.persistence.entity.ArtistEntity;
import ai.suno.studio.persistence.entity.GenerationJobEntity;
import ai.suno.studio.persistence.entity.PlayEventEntity;
import ai.suno.studio.persistence.entity.TrackEntity;

/**
 * Builds and holds the single {@link SessionFactory} used by the platform.
 *
 * <p>Configuration comes from {@code hibernate.cfg.xml}; individual settings can
 * be overridden programmatically, which is how the integration tests point the
 * factory at an in-memory database.</p>
 */
public final class HibernateSessionFactory {

    private static final Logger LOG = Logger.getLogger(HibernateSessionFactory.class);

    private static SessionFactory sessionFactory;

    private HibernateSessionFactory() {
    }

    public static synchronized SessionFactory get() {
        if (sessionFactory == null) {
            sessionFactory = build(new Properties());
        }
        return sessionFactory;
    }

    public static synchronized SessionFactory build(Properties overrides) {
        try {
            Configuration configuration = new Configuration();
            configuration.configure("hibernate.cfg.xml");
            configuration.addAnnotatedClass(ArtistEntity.class);
            configuration.addAnnotatedClass(TrackEntity.class);
            configuration.addAnnotatedClass(GenerationJobEntity.class);
            configuration.addAnnotatedClass(PlayEventEntity.class);
            configuration.addProperties(overrides);

            ServiceRegistry registry = new StandardServiceRegistryBuilder()
                    .applySettings(configuration.getProperties())
                    .build();
            LOG.info("building hibernate session factory for "
                    + configuration.getProperty("hibernate.connection.url"));
            return configuration.buildSessionFactory(registry);
        } catch (RuntimeException e) {
            LOG.fatal("cannot build the hibernate session factory", e);
            throw e;
        }
    }

    public static synchronized void shutdown() {
        if (sessionFactory != null) {
            sessionFactory.close();
            sessionFactory = null;
        }
    }
}
