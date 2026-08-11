package ai.suno.studio.api.web;

import javax.servlet.http.HttpServletRequest;

import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ai.suno.studio.api.service.GenerationService;
import ai.suno.studio.api.web.dto.GenerationRequest;
import ai.suno.studio.api.web.dto.GenerationResponse;
import ai.suno.studio.api.web.dto.TrackResponse;
import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.entity.GenerationJobEntity;

/**
 * Generation endpoints.
 *
 * <ul>
 *   <li>{@code POST /v1/generations} queues a render, or renders a preview
 *       inline when {@code previewSeconds} is set,</li>
 *   <li>{@code GET /v1/generations/{jobId}} reports job status, checkpoint and
 *       — once a worker has finished it — the resulting track,</li>
 *   <li>{@code GET /v1/generations/expand} shows the expanded prompt.</li>
 * </ul>
 */
@RestController
@RequestMapping("/v1/generations")
public class GenerationController {

    private static final Logger LOG = Logger.getLogger(GenerationController.class);

    private final GenerationService generationService;
    private final CatalogRepository repository;

    @Autowired
    public GenerationController(GenerationService generationService, CatalogRepository repository) {
        this.generationService = generationService;
        this.repository = repository;
    }

    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<GenerationResponse> create(@RequestBody GenerationRequest request,
                                                     HttpServletRequest httpRequest) {
        LOG.info("generation request from " + httpRequest.getRemoteAddr()
                + " user-agent=" + httpRequest.getHeader("User-Agent"));

        if (request.isPreview()) {
            Track track = generationService.renderPreview(request.getArtistHandle(), request.getPrompt(),
                    request.getPreviewSeconds().intValue(), request.getSeed());
            GenerationResponse response = new GenerationResponse();
            response.setTrack(TrackResponse.from(track));
            return new ResponseEntity<GenerationResponse>(response, HttpStatus.CREATED);
        }

        GenerationJob job = generationService.submit(request.getArtistHandle(), request.getPrompt(),
                request.getLyrics(), request.getStems(), request.getFormat(), request.getSeed());
        GenerationResponse response = GenerationResponse.from(job,
                generationService.previewExpansion(request.getPrompt()), generationService.queueDepth());
        return new ResponseEntity<GenerationResponse>(response, HttpStatus.ACCEPTED);
    }

    @RequestMapping(value = "/{jobId}", method = RequestMethod.GET)
    public ResponseEntity<GenerationResponse> status(@PathVariable("jobId") String jobId) {
        GenerationJobEntity entity = repository.jobs().findByJobId(jobId);
        if (entity == null) {
            return new ResponseEntity<GenerationResponse>(HttpStatus.NOT_FOUND);
        }
        GenerationResponse response = GenerationResponse.from(entity,
                generationService.previewExpansion(entity.getPromptText()), generationService.queueDepth());
        if (entity.getResultTrackPublicId() != null) {
            Track track = repository.findTrack(entity.getResultTrackPublicId());
            if (track != null) {
                response.setTrack(TrackResponse.from(track));
            }
        }
        return new ResponseEntity<GenerationResponse>(response, HttpStatus.OK);
    }

    @RequestMapping(value = "/expand", method = RequestMethod.GET)
    public String expand(@RequestParam("prompt") String prompt) {
        return generationService.previewExpansion(prompt);
    }

    @RequestMapping(value = "/queue-depth", method = RequestMethod.GET)
    public Long queueDepth() {
        return Long.valueOf(generationService.queueDepth());
    }
}
