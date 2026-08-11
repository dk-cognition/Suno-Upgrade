package ai.suno.studio.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the Suno Studio API tier.
 *
 * <p>Runs on an embedded Tomcat and exposes the catalog, generation and
 * diagnostics endpoints. The generation pipeline runs in-process, so a worker and
 * an API node are the same artifact started with a different profile.</p>
 */
@SpringBootApplication
public class SunoStudioApplication {

    public static void main(String[] args) {
        SpringApplication.run(SunoStudioApplication.class, args);
    }
}
