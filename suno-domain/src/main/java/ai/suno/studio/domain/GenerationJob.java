package ai.suno.studio.domain;

import java.io.Serializable;
import java.util.Date;

import org.apache.commons.lang.builder.ToStringBuilder;

/**
 * A unit of work handed to the generation pipeline.
 */
public class GenerationJob implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String jobId;
    private Artist artist;
    private Prompt prompt;
    private JobStatus status = JobStatus.QUEUED;
    private String modelCheckpoint;
    private int requestedStems = 2;
    private AudioFormat requestedFormat = AudioFormat.MP3_320;
    private Date submittedAt;
    private Date startedAt;
    private Date finishedAt;
    private String failureReason;
    private Track result;

    public GenerationJob() {
    }

    public GenerationJob(String jobId, Artist artist, Prompt prompt) {
        this.jobId = jobId;
        this.artist = artist;
        this.prompt = prompt;
        this.submittedAt = new Date();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getJobId() {
        return jobId;
    }

    public void setJobId(String jobId) {
        this.jobId = jobId;
    }

    public Artist getArtist() {
        return artist;
    }

    public void setArtist(Artist artist) {
        this.artist = artist;
    }

    public Prompt getPrompt() {
        return prompt;
    }

    public void setPrompt(Prompt prompt) {
        this.prompt = prompt;
    }

    public JobStatus getStatus() {
        return status;
    }

    public String getModelCheckpoint() {
        return modelCheckpoint;
    }

    public void setModelCheckpoint(String modelCheckpoint) {
        this.modelCheckpoint = modelCheckpoint;
    }

    public int getRequestedStems() {
        return requestedStems;
    }

    public void setRequestedStems(int requestedStems) {
        this.requestedStems = requestedStems;
    }

    public AudioFormat getRequestedFormat() {
        return requestedFormat;
    }

    public void setRequestedFormat(AudioFormat requestedFormat) {
        this.requestedFormat = requestedFormat;
    }

    public Date getSubmittedAt() {
        return copy(submittedAt);
    }

    public void setSubmittedAt(Date submittedAt) {
        this.submittedAt = copy(submittedAt);
    }

    public Date getStartedAt() {
        return copy(startedAt);
    }

    public Date getFinishedAt() {
        return copy(finishedAt);
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Track getResult() {
        return result;
    }

    /** Moves the job to {@code next}, rejecting transitions the flow forbids. */
    public void transitionTo(JobStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException("cannot move job " + jobId + " from " + status + " to " + next);
        }
        this.status = next;
        if (next == JobStatus.RENDERING) {
            this.startedAt = new Date();
        }
        if (next.isTerminal()) {
            this.finishedAt = new Date();
        }
    }

    public void complete(Track track) {
        this.result = track;
        transitionTo(JobStatus.COMPLETED);
    }

    public void fail(String reason) {
        this.failureReason = reason;
        transitionTo(JobStatus.FAILED);
    }

    /** Wall clock time spent rendering, or {@code -1} if not finished. */
    public long renderMillis() {
        if (startedAt == null || finishedAt == null) {
            return -1L;
        }
        return finishedAt.getTime() - startedAt.getTime();
    }

    private static Date copy(Date value) {
        return value == null ? null : new Date(value.getTime());
    }

    @Override
    public String toString() {
        return new ToStringBuilder(this)
                .append("jobId", jobId)
                .append("status", status)
                .append("modelCheckpoint", modelCheckpoint)
                .toString();
    }
}
