package ai.suno.studio.api.web.dto;

import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.GenerationJob;

/**
 * Response view of a queued or completed generation job.
 */
public class GenerationResponse {

    private String jobId;
    private String status;
    private String modelCheckpoint;
    private String expandedPrompt;
    private int requestedStems;
    private String submittedAt;
    private long queueDepth;
    private TrackResponse track;

    public static GenerationResponse from(GenerationJob job, String expandedPrompt, long queueDepth) {
        GenerationResponse response = new GenerationResponse();
        response.jobId = job.getJobId();
        response.status = job.getStatus().name();
        response.modelCheckpoint = job.getModelCheckpoint();
        response.expandedPrompt = expandedPrompt;
        response.requestedStems = job.getRequestedStems();
        response.submittedAt = job.getSubmittedAt() == null
                ? null
                : LegacyDates.formatPartnerTimestamp(job.getSubmittedAt());
        response.queueDepth = queueDepth;
        if (job.getResult() != null) {
            response.track = TrackResponse.from(job.getResult());
        }
        return response;
    }

    public String getJobId() {
        return jobId;
    }

    public String getStatus() {
        return status;
    }

    public String getModelCheckpoint() {
        return modelCheckpoint;
    }

    public String getExpandedPrompt() {
        return expandedPrompt;
    }

    public int getRequestedStems() {
        return requestedStems;
    }

    public String getSubmittedAt() {
        return submittedAt;
    }

    public long getQueueDepth() {
        return queueDepth;
    }

    public TrackResponse getTrack() {
        return track;
    }

    public void setTrack(TrackResponse track) {
        this.track = track;
    }
}
