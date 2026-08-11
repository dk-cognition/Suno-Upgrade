package ai.suno.studio.api.config;

import java.util.Properties;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;

import org.apache.log4j.Logger;
import org.hibernate.SessionFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import ai.suno.studio.common.config.PlatformSettings;
import ai.suno.studio.generation.GenerationPipeline;
import ai.suno.studio.generation.model.ModelRegistry;
import ai.suno.studio.generation.prompt.PromptTemplateEngine;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.HibernateSessionFactory;

/**
 * Wires the platform components into the Spring context.
 *
 * <p>Hibernate is bootstrapped by our own factory rather than by Spring Boot's
 * JPA auto-configuration, because the DAOs are written against the native
 * Hibernate {@code Criteria} API.</p>
 */
@Configuration
public class StudioConfig {

    private static final Logger LOG = Logger.getLogger(StudioConfig.class);

    @Value("${suno.jdbc.url:jdbc:h2:mem:suno;DB_CLOSE_DELAY=-1}")
    private String jdbcUrl;

    @Value("${suno.model.adapters:}")
    private String extraAdapters;

    private SessionFactory sessionFactory;
    private GenerationPipeline pipeline;

    @PostConstruct
    public void logStartup() {
        PlatformSettings settings = PlatformSettings.get();
        LOG.info("starting suno-api against " + jdbcUrl
                + " with maxConcurrentRenders=" + settings.maxConcurrentRenders()
                + " modelBucket=" + settings.modelBucket());
    }

    @Bean
    public PlatformSettings platformSettings() {
        return PlatformSettings.get();
    }

    @Bean
    public SessionFactory sessionFactory() {
        Properties overrides = new Properties();
        overrides.setProperty("hibernate.connection.url", jdbcUrl);
        sessionFactory = HibernateSessionFactory.build(overrides);
        return sessionFactory;
    }

    @Bean
    public CatalogRepository catalogRepository(SessionFactory sessionFactory) {
        return new CatalogRepository(sessionFactory);
    }

    @Bean
    public ModelRegistry modelRegistry() {
        ModelRegistry registry = new ModelRegistry();
        registry.registerFromProperty(extraAdapters);
        return registry;
    }

    @Bean
    public PromptTemplateEngine promptTemplateEngine() {
        return new PromptTemplateEngine();
    }

    @Bean
    public GenerationPipeline generationPipeline(ModelRegistry registry, PromptTemplateEngine templateEngine,
                                                 PlatformSettings settings) {
        pipeline = new GenerationPipeline(registry, templateEngine, settings.maxConcurrentRenders(),
                settings.maxRenderDurationSeconds());
        return pipeline;
    }

    @PreDestroy
    public void shutdown() {
        if (pipeline != null) {
            pipeline.shutdown();
        }
        if (sessionFactory != null && !sessionFactory.isClosed()) {
            sessionFactory.close();
        }
        LOG.info("suno-api shut down");
    }
}
