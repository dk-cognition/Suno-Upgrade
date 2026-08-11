package ai.suno.studio.domain;

import java.io.Serializable;
import java.util.Date;

import org.apache.commons.lang.builder.ToStringBuilder;

/**
 * A rendered track in the catalog.
 */
public class Track implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String publicId;
    private String title;
    private Artist artist;
    private Prompt prompt;
    private AudioFormat format = AudioFormat.MP3_320;
    private int durationSeconds;
    private int sampleRate;
    private String fingerprint;
    private String storageKey;
    private long playCount;
    private Date createdAt;
    private LicenseTier licenseTier = LicenseTier.FREE;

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

    public Date getCreatedAt() {
        return createdAt == null ? null : new Date(createdAt.getTime());
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt == null ? null : new Date(createdAt.getTime());
    }

    public LicenseTier getLicenseTier() {
        return licenseTier;
    }

    public void setLicenseTier(LicenseTier licenseTier) {
        this.licenseTier = licenseTier;
    }

    /** Approximate size of the delivered asset, used for CDN budgeting. */
    public long estimatedBytes() {
        if (format.isLossy()) {
            int kbps = format == AudioFormat.MP3_128 ? 128 : 320;
            return (long) durationSeconds * kbps * 1000L / 8L;
        }
        return (long) durationSeconds * sampleRate * 2L * 2L;
    }

    public String downloadFileName() {
        String base = title == null ? publicId : title.replaceAll("[^A-Za-z0-9]+", "-").toLowerCase();
        return base + "." + format.getExtension();
    }

    @Override
    public String toString() {
        return new ToStringBuilder(this)
                .append("publicId", publicId)
                .append("title", title)
                .append("format", format)
                .append("durationSeconds", durationSeconds)
                .toString();
    }
}
