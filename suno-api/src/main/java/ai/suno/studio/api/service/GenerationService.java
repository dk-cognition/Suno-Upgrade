package ai.suno.studio.api.service;

import java.util.List;
import java.util.UUID;

import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import ai.suno.studio.common.config.PlatformSettings;
import ai.suno.studio.common.text.PromptSanitizer;
import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.AudioFormat;
import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.Track;
import ai.suno.studio.generation.GenerationPipeline;
import ai.suno.studio.generation.model.ModelRegistry;
import ai.suno.studio.generation.prompt.PromptTemplateEngine;
import ai.suno.studio.persistence.CatalogRepository;

/**
 * Application service behind the generation endpoints.
 *
 * <p>Requests are validated, sanitized and persisted as a queued job. Small
 * previews are rendered inline; full length renders are picked up by a worker
 * from the job table.</p>
 */
@Service
public class GenerationService {

    private static final Logger LOG = Logger.getLogger(GenerationService.class);

    /** Longest render we are willing to do inline on an API thread. */
    public static final int MAX_INLINE_SECONDS = 30;

    private final CatalogRepository repository;
    private final GenerationPipeline pipeline;
    private final PromptTemplateEngine templateEngine;
    private final ModelRegistry registry;
    private final PlatformSettings settings;
    private final PromptSanitizer sanitizer;

    @Autowired
    public GenerationService(CatalogRepository repository, GenerationPipeline pipeline,
                            PromptTemplateEngine templateEngine, ModelRegistry registry,
                            PlatformSettings settings) {
        this.repository = repository;
        this.pipeline = pipeline;
        this.templateEngine = templateEngine;
        this.registry = registry;
        this.settings = settings;
        this.sanitizer = new PromptSanitizer(settings.maxPromptLength());
    }

    public GenerationJob submit(String artistHandle, String rawPrompt, String lyrics, int stems, String format) {
        return submit(artistHandle, rawPrompt, lyrics, stems, format, null);
    }

    /** Validates and queues a job, returning the assigned job id. */
    public GenerationJob submit(String artistHandle, String rawPrompt, String lyrics, int stems, String format,
                                Long seed) {
        Artist artist = repository.findArtist(artistHandle);
        if (artist == null) {
            throw new IllegalArgumentException("unknown artist: " + artistHandle);
        }
        if (!artist.canGenerate()) {
            throw new IllegalStateException("artist " + artistHandle + " is suspended");
        }
        if (!artist.canRequestStems(stems)) {
            throw new IllegalArgumentException(artist.getLicenseTier()
                    + " allows at most " + artist.getLicenseTier().getMaxStems() + " stems");
        }

        Prompt prompt = buildPrompt(rawPrompt, lyrics);
        prompt.setSeed(seed);
        GenerationJob job = new GenerationJob("job_" + UUID.randomUUID().toString().replace("-", ""), artist, prompt);
        job.setRequestedStems(stems);
        job.setRequestedFormat(AudioFormat.fromWireName(format));
        job.setModelCheckpoint(templateEngine.chooseCheckpoint(prompt.getStyleTags()));
        repository.enqueue(job);
        LOG.info("queued " + job.getJobId() + " for " + artistHandle
                + " on checkpoint " + job.getModelCheckpoint());
        return job;
    }

    public Track renderPreview(String artistHandle, String rawPrompt, int seconds) {
        return renderPreview(artistHandle, rawPrompt, seconds, null);
    }

    /**
     * Renders a short preview inline and stores the resulting track.
     *
     * <p>A {@code seed} makes the render reproducible, which is what lets the
     * fingerprint check below collapse repeat requests onto the track we
     * already stored. Without one the pipeline seeds itself from the clock and
     * every call yields a new track.</p>
     */
    public Track renderPreview(String artistHandle, String rawPrompt, int seconds, Long seed) {
        if (seconds > MAX_INLINE_SECONDS) {
            throw new IllegalArgumentException("previews are limited to " + MAX_INLINE_SECONDS + " seconds");
        }
        GenerationJob job = submit(artistHandle, rawPrompt, null, 2, AudioFormat.MP3_128.name(), seed);
        Track track = pipeline.render(job, seconds);

        Track duplicate = repository.findDuplicate(track.getFingerprint());
        if (duplicate != null) {
            LOG.info("preview for " + job.getJobId() + " matched existing track " + duplicate.getPublicId());
            return duplicate;
        }
        return repository.saveTrack(track);
    }

    public Prompt buildPrompt(String rawPrompt, String lyrics) {
        String sanitized = sanitizer.sanitize(rawPrompt);
        if (sanitized.length() == 0) {
            throw new IllegalArgumentException("prompt is empty after sanitisation");
        }
        Prompt prompt = new Prompt(sanitized);
        prompt.setStyleTags(sanitizer.extractStyleTags(rawPrompt));
        prompt.setLyrics(lyrics);
        return prompt;
    }

    public String previewExpansion(String rawPrompt) {
        return templateEngine.expand(buildPrompt(rawPrompt, null), null);
    }

    /** Checkpoints that can serve the platform's default sample rate. */
    public List<String> availableCheckpoints() {
        return registry.checkpointsAtLeast(settings.defaultSampleRate());
    }

    public long queueDepth() {
        return repository.queueDepth();
    }
}
