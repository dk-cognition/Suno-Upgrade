package ai.suno.studio.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

import ai.suno.studio.domain.AudioFormat;
import ai.suno.studio.domain.JobStatus;

/**
 * {@code generation_job} table mapping. The queue is polled by the render
 * workers with a {@code SELECT ... FOR UPDATE} on this table.
 */
@Entity
@Table(name = "generation_job")
public class GenerationJobEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "generation_job_id")
    private Long id;

    @Column(name = "job_id", nullable = false, unique = true, length = 40)
    private String jobId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "artist_id")
    private ArtistEntity artist;

    @Column(name = "prompt_text", length = 1000)
    private String promptText;

    @Column(name = "style_tags", length = 500)
    private String styleTags;

    @Column(name = "lyrics", length = 4000)
    private String lyrics;

    @Column(name = "seed")
    private Long seed;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private JobStatus status = JobStatus.QUEUED;

    @Column(name = "model_checkpoint", length = 64)
    private String modelCheckpoint;

    @Column(name = "requested_stems", nullable = false)
    private int requestedStems = 2;

    @Enumerated(EnumType.STRING)
    @Column(name = "requested_format", nullable = false, length = 16)
    private AudioFormat requestedFormat = AudioFormat.MP3_320;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "result_track_public_id", length = 40)
    private String resultTrackPublicId;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "submitted_at", nullable = false)
    private Date submittedAt;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "started_at")
    private Date startedAt;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "finished_at")
    private Date finishedAt;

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

    public ArtistEntity getArtist() {
        return artist;
    }

    public void setArtist(ArtistEntity artist) {
        this.artist = artist;
    }

    public String getPromptText() {
        return promptText;
    }

    public void setPromptText(String promptText) {
        this.promptText = promptText;
    }

    public String getStyleTags() {
        return styleTags;
    }

    public void setStyleTags(String styleTags) {
        this.styleTags = styleTags;
    }

    public String getLyrics() {
        return lyrics;
    }

    public void setLyrics(String lyrics) {
        this.lyrics = lyrics;
    }

    public Long getSeed() {
        return seed;
    }

    public void setSeed(Long seed) {
        this.seed = seed;
    }

    public JobStatus getStatus() {
        return status;
    }

    public void setStatus(JobStatus status) {
        this.status = status;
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

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public String getResultTrackPublicId() {
        return resultTrackPublicId;
    }

    public void setResultTrackPublicId(String resultTrackPublicId) {
        this.resultTrackPublicId = resultTrackPublicId;
    }

    public Date getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Date submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Date getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Date startedAt) {
        this.startedAt = startedAt;
    }

    public Date getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(Date finishedAt) {
        this.finishedAt = finishedAt;
    }
}
