package ai.suno.studio.domain.manifest;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;

/**
 * XML manifest that travels with every delivered asset.
 *
 * <p>The manifest is what the royalty reporting partner ingests, and it is also
 * archived in the cold storage bucket so a render can be reproduced later from
 * the checkpoint, seed and prompt alone.</p>
 */
@XmlRootElement(name = "trackManifest")
@XmlAccessorType(XmlAccessType.FIELD)
public class TrackManifest {

    @XmlAttribute(name = "schemaVersion")
    private String schemaVersion = "1.3";

    @XmlElement(name = "trackId", required = true)
    private String trackId;

    @XmlElement(name = "title")
    private String title;

    @XmlElement(name = "artistHandle")
    private String artistHandle;

    @XmlElement(name = "prompt")
    private String prompt;

    @XmlElementWrapper(name = "styleTags")
    @XmlElement(name = "tag")
    private List<String> styleTags = new ArrayList<String>();

    @XmlElement(name = "modelCheckpoint")
    private String modelCheckpoint;

    @XmlElement(name = "seed")
    private Long seed;

    @XmlElement(name = "durationSeconds")
    private int durationSeconds;

    @XmlElement(name = "sampleRate")
    private int sampleRate;

    @XmlElement(name = "fingerprint")
    private String fingerprint;

    @XmlElement(name = "renderedAt")
    private Date renderedAt;

    @XmlElementWrapper(name = "stems")
    @XmlElement(name = "stem")
    private List<StemDescriptor> stems = new ArrayList<StemDescriptor>();

    public String getSchemaVersion() {
        return schemaVersion;
    }

    public void setSchemaVersion(String schemaVersion) {
        this.schemaVersion = schemaVersion;
    }

    public String getTrackId() {
        return trackId;
    }

    public void setTrackId(String trackId) {
        this.trackId = trackId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getArtistHandle() {
        return artistHandle;
    }

    public void setArtistHandle(String artistHandle) {
        this.artistHandle = artistHandle;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    public List<String> getStyleTags() {
        return styleTags;
    }

    public void setStyleTags(List<String> styleTags) {
        this.styleTags = styleTags;
    }

    public String getModelCheckpoint() {
        return modelCheckpoint;
    }

    public void setModelCheckpoint(String modelCheckpoint) {
        this.modelCheckpoint = modelCheckpoint;
    }

    public Long getSeed() {
        return seed;
    }

    public void setSeed(Long seed) {
        this.seed = seed;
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

    public Date getRenderedAt() {
        return renderedAt == null ? null : new Date(renderedAt.getTime());
    }

    public void setRenderedAt(Date renderedAt) {
        this.renderedAt = renderedAt == null ? null : new Date(renderedAt.getTime());
    }

    public List<StemDescriptor> getStems() {
        return stems;
    }

    public void setStems(List<StemDescriptor> stems) {
        this.stems = stems;
    }

    public void addStem(StemDescriptor stem) {
        this.stems.add(stem);
    }
}
