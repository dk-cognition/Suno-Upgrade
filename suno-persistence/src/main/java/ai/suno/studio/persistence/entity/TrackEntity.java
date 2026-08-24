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
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.Track;

/**
 * {@code track} table mapping. The prompt is denormalised onto the row because
 * the catalog search screens always need it.
 */
@Entity
@Table(name = "track")
public class TrackEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "track_id")
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, length = 40)
    private String publicId;

    @Column(name = "title", length = 200)
    private String title;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "artist_id")
    private ArtistEntity artist;

    @Column(name = "prompt_text", length = 1000)
    private String promptText;

    @Column(name = "style_tags", length = 500)
    private String styleTags;

    @Enumerated(EnumType.STRING)
    @Column(name = "audio_format", nullable = false, length = 16)
    private AudioFormat format = AudioFormat.MP3_320;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(name = "sample_rate", nullable = false)
    private int sampleRate;

    @Column(name = "fingerprint", length = 64)
    private String fingerprint;

    @Column(name = "storage_key", length = 400)
    private String storageKey;

    @Column(name = "play_count", nullable = false)
    private long playCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "license_tier", nullable = false, length = 32)
    private LicenseTier licenseTier = LicenseTier.FREE;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "created_at")
    private Date createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPublicId() {
        return publicId;
    }

    public void setPublicId(String publicId) {
        this.publicId = publicId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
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

    public AudioFormat getFormat() {
        return format;
    }

    public void setFormat(AudioFormat format) {
        this.format = format;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(int durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public void setSampleRate(int sampleRate) {
        this.sampleRate = sampleRate;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = fingerprint;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

    public long getPlayCount() {
        return playCount;
    }

    public void setPlayCount(long playCount) {
        this.playCount = playCount;
    }

    public LicenseTier getLicenseTier() {
        return licenseTier;
    }

    public void setLicenseTier(LicenseTier licenseTier) {
        this.licenseTier = licenseTier;
    }

    public Date getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt;
    }

    public Track toDomain() {
        Track track = new Track();
        track.setId(id);
        track.setPublicId(publicId);
        track.setTitle(title);
        track.setArtist(artist == null ? null : artist.toDomain());
        track.setFormat(format);
        track.setDurationSeconds(durationSeconds);
        track.setSampleRate(sampleRate);
        track.setFingerprint(fingerprint);
        track.setStorageKey(storageKey);
        track.setPlayCount(playCount);
        track.setLicenseTier(licenseTier);
        track.setCreatedAt(createdAt);
        Prompt prompt = new Prompt(promptText);
        if (styleTags != null && styleTags.length() > 0) {
            String[] tags = styleTags.split(",");
            for (int i = 0; i < tags.length; i++) {
                prompt.addStyleTag(tags[i].trim());
            }
        }
        track.setPrompt(prompt);
        return track;
    }

    public static TrackEntity fromDomain(Track track, ArtistEntity artist) {
        TrackEntity entity = new TrackEntity();
        entity.setId(track.getId());
        entity.setPublicId(track.getPublicId());
        entity.setTitle(track.getTitle());
        entity.setArtist(artist);
        entity.setFormat(track.getFormat());
        entity.setDurationSeconds(track.getDurationSeconds());
        entity.setSampleRate(track.getSampleRate());
        entity.setFingerprint(track.getFingerprint());
        entity.setStorageKey(track.getStorageKey());
        entity.setPlayCount(track.getPlayCount());
        entity.setLicenseTier(track.getLicenseTier());
        entity.setCreatedAt(track.getCreatedAt() == null ? new Date() : track.getCreatedAt());
        if (track.getPrompt() != null) {
            entity.setPromptText(track.getPrompt().getText());
            entity.setStyleTags(track.getPrompt().styleTagsAsCsv());
        }
        return entity;
    }
}
