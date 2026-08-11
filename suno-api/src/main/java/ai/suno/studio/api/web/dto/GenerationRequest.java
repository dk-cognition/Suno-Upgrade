package ai.suno.studio.api.web.dto;

/**
 * Request body of {@code POST /v1/generations}.
 */
public class GenerationRequest {

    private String artistHandle;
    private String prompt;
    private String lyrics;
    private int stems = 2;
    private String format = "MP3_320";
    private Integer previewSeconds;
    private Long seed;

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

    public String getLyrics() {
        return lyrics;
    }

    public void setLyrics(String lyrics) {
        this.lyrics = lyrics;
    }

    public int getStems() {
        return stems;
    }

    public void setStems(int stems) {
        this.stems = stems;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public Integer getPreviewSeconds() {
        return previewSeconds;
    }

    public void setPreviewSeconds(Integer previewSeconds) {
        this.previewSeconds = previewSeconds;
    }

    public Long getSeed() {
        return seed;
    }

    public void setSeed(Long seed) {
        this.seed = seed;
    }

    public boolean isPreview() {
        return previewSeconds != null && previewSeconds.intValue() > 0;
    }
}
