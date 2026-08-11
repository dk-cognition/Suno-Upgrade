package ai.suno.studio.generation;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.apache.log4j.Logger;

import ai.suno.studio.common.concurrent.RenderThreadFactory;
import ai.suno.studio.common.hash.AudioFingerprint;
import ai.suno.studio.domain.AudioFormat;
import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.JobStatus;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.Track;
import ai.suno.studio.generation.audio.MasteringChain;
import ai.suno.studio.generation.audio.StemMixer;
import ai.suno.studio.generation.audio.WaveformStatistics;
import ai.suno.studio.generation.model.ModelAdapter;
import ai.suno.studio.generation.model.ModelRegistry;
import ai.suno.studio.generation.prompt.PromptTemplateEngine;

/**
 * Runs a {@link GenerationJob} end to end.
 *
 * <ol>
 *   <li>expand the prompt through the template engine,</li>
 *   <li>pick a checkpoint and render every stem in parallel,</li>
 *   <li>mix down, master and fingerprint the result,</li>
 *   <li>publish a {@link Track} back onto the job.</li>
 * </ol>
 *
 * <p>Stem rendering is CPU bound, so the pool is sized from
 * {@code suno.render.maxConcurrent}. The pipeline itself is stateless and safe
 * to share between worker threads.</p>
 */
public class GenerationPipeline {

    private static final Logger LOG = Logger.getLogger(GenerationPipeline.class);

    /** Fallback for {@code suno.render.maxDurationSeconds}. */
    public static final int DEFAULT_MAX_DURATION_SECONDS = 240;

    /** Stems rendered for each requested stem count, in mix order. */
    private static final String[] STEM_ORDER = { "drums", "bass", "vocals", "keys", "guitar", "fx" };

    private final ModelRegistry registry;
    private final PromptTemplateEngine templateEngine;
    private final MasteringChain masteringChain;
    private final AudioFingerprint fingerprinter;
    private final ExecutorService renderPool;
    private final int maxDurationSeconds;

    public GenerationPipeline(ModelRegistry registry, PromptTemplateEngine templateEngine, int maxConcurrentStems) {
        this(registry, templateEngine, maxConcurrentStems, DEFAULT_MAX_DURATION_SECONDS);
    }

    public GenerationPipeline(ModelRegistry registry, PromptTemplateEngine templateEngine, int maxConcurrentStems,
                              int maxDurationSeconds) {
        this.registry = registry;
        this.templateEngine = templateEngine;
        this.maxDurationSeconds = maxDurationSeconds;
        this.masteringChain = new MasteringChain();
        this.fingerprinter = new AudioFingerprint();
        this.renderPool = Executors.newFixedThreadPool(maxConcurrentStems,
                new RenderThreadFactory("suno-render", true));
    }

    /** Renders the job, mutating its status and attaching the resulting track. */
    public Track render(GenerationJob job, int durationSeconds) {
        if (durationSeconds <= 0) {
            throw new IllegalArgumentException("durationSeconds must be positive");
        }
        if (durationSeconds > maxDurationSeconds) {
            throw new IllegalArgumentException("renders are limited to " + maxDurationSeconds + " seconds");
        }
        Prompt prompt = job.getPrompt();
        Map<String, Object> context = new HashMap<String, Object>();
        context.put("durationSeconds", Integer.valueOf(durationSeconds));
        String expanded = templateEngine.expand(prompt, context);

        String checkpoint = job.getModelCheckpoint() == null
                ? templateEngine.chooseCheckpoint(prompt.getStyleTags())
                : job.getModelCheckpoint();
        ModelAdapter adapter = registry.resolveOrDefault(checkpoint);
        job.setModelCheckpoint(adapter.checkpointName());

        if (job.getStatus() == JobStatus.QUEUED) {
            job.transitionTo(JobStatus.RENDERING);
        }

        long seed = prompt.getSeed() == null ? System.nanoTime() : prompt.getSeed().longValue();
        int sampleCount = durationSeconds * adapter.nativeSampleRate();
        Map<String, short[]> stems = renderStems(adapter, expanded, seed, sampleCount, job.getRequestedStems());

        job.transitionTo(JobStatus.MASTERING);
        short[] mixdown = new StemMixer()
                .withGain("drums", 1.0d)
                .withGain("bass", 0.9d)
                .withGain("vocals", 1.1d)
                .mix(stems);
        short[] mastered = masteringChain.master(mixdown);

        WaveformStatistics statistics = WaveformStatistics.of(mastered);
        LOG.info("job " + job.getJobId() + " mastered: " + statistics);

        Track track = new Track();
        track.setPublicId("trk_" + fingerprinter.fingerprintText(job.getJobId()).substring(0, 12)
                .replaceAll("[^A-Za-z0-9]", "0"));
        track.setTitle(prompt.getText());
        track.setArtist(job.getArtist());
        track.setPrompt(prompt);
        track.setFormat(job.getRequestedFormat() == null ? AudioFormat.MP3_320 : job.getRequestedFormat());
        track.setDurationSeconds(durationSeconds);
        track.setSampleRate(adapter.nativeSampleRate());
        track.setFingerprint(fingerprinter.fingerprint(mastered, adapter.nativeSampleRate()));
        track.setStorageKey("s3://suno-audio/" + job.getJobId() + "." + track.getFormat().getExtension());
        track.setCreatedAt(new Date());
        if (job.getArtist() != null) {
            track.setLicenseTier(job.getArtist().getLicenseTier());
        }

        job.complete(track);
        return track;
    }

    /** Renders each stem on the pool and returns them in mix order. */
    Map<String, short[]> renderStems(final ModelAdapter adapter, final String expandedPrompt, final long seed,
                                     final int sampleCount, int requestedStems) {
        List<String> stemNames = stemNames(requestedStems);
        Map<String, Future<short[]>> pending = new LinkedHashMap<String, Future<short[]>>();
        for (int i = 0; i < stemNames.size(); i++) {
            final String stem = stemNames.get(i);
            final long stemSeed = seed + i;
            pending.put(stem, renderPool.submit(new Callable<short[]>() {
                public short[] call() {
                    return adapter.synthesize(expandedPrompt, stem, stemSeed, sampleCount);
                }
            }));
        }

        Map<String, short[]> stems = new LinkedHashMap<String, short[]>();
        for (int i = 0; i < stemNames.size(); i++) {
            String stem = stemNames.get(i);
            stems.put(stem, awaitStem(stem, pending.get(stem)));
        }
        return stems;
    }

    private short[] awaitStem(String stem, Future<short[]> future) {
        try {
            return future.get(5, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while rendering stem " + stem, e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("stem " + stem + " failed to render", e.getCause());
        } catch (java.util.concurrent.TimeoutException e) {
            future.cancel(true);
            throw new IllegalStateException("stem " + stem + " timed out", e);
        }
    }

    static List<String> stemNames(int requestedStems) {
        int count = Math.max(1, Math.min(requestedStems, STEM_ORDER.length));
        List<String> names = new ArrayList<String>();
        for (int i = 0; i < count; i++) {
            names.add(STEM_ORDER[i]);
        }
        return names;
    }

    public void shutdown() {
        renderPool.shutdown();
        try {
            if (!renderPool.awaitTermination(30, TimeUnit.SECONDS)) {
                renderPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            renderPool.shutdownNow();
        }
    }
}
