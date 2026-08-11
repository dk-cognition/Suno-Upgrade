package ai.suno.studio.domain;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.lang.StringUtils;
import org.apache.commons.lang.builder.ToStringBuilder;

/**
 * The sanitized text and style tags a generation job renders from.
 */
public class Prompt implements Serializable {

    private static final long serialVersionUID = 1L;

    private String text;
    private List<String> styleTags = new ArrayList<String>();
    private String lyrics;
    private boolean instrumental;
    private Integer bpm;
    private String musicalKey;
    private Long seed;

    public Prompt() {
    }

    public Prompt(String text) {
        this.text = text;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public List<String> getStyleTags() {
        return Collections.unmodifiableList(styleTags);
    }

    public void setStyleTags(List<String> styleTags) {
        this.styleTags = styleTags == null ? new ArrayList<String>() : new ArrayList<String>(styleTags);
    }

    public void addStyleTag(String tag) {
        if (StringUtils.isNotBlank(tag) && !styleTags.contains(tag)) {
            styleTags.add(tag);
        }
    }

    public String getLyrics() {
        return lyrics;
    }

    public void setLyrics(String lyrics) {
        this.lyrics = lyrics;
    }

    public boolean isInstrumental() {
        return instrumental || StringUtils.isBlank(lyrics);
    }

    public void setInstrumental(boolean instrumental) {
        this.instrumental = instrumental;
    }

    public Integer getBpm() {
        return bpm;
    }

    public void setBpm(Integer bpm) {
        this.bpm = bpm;
    }

    public String getMusicalKey() {
        return musicalKey;
    }

    public void setMusicalKey(String musicalKey) {
        this.musicalKey = musicalKey;
    }

    public Long getSeed() {
        return seed;
    }

    public void setSeed(Long seed) {
        this.seed = seed;
    }

    /** Joined style tags, as stored on the job row. */
    public String styleTagsAsCsv() {
        return StringUtils.join(styleTags.toArray(), ",");
    }

    @Override
    public String toString() {
        return new ToStringBuilder(this)
                .append("text", StringUtils.abbreviate(text, 60))
                .append("styleTags", styleTagsAsCsv())
                .append("instrumental", isInstrumental())
                .toString();
    }
}
