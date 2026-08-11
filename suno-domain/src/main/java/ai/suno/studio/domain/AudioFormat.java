package ai.suno.studio.domain;

/**
 * Delivery formats supported by the encoder farm.
 */
public enum AudioFormat {

    WAV("wav", "audio/wav", false),
    MP3_320("mp3", "audio/mpeg", true),
    MP3_128("mp3", "audio/mpeg", true),
    OGG("ogg", "audio/ogg", true);

    private final String extension;
    private final String mimeType;
    private final boolean lossy;

    private AudioFormat(String extension, String mimeType, boolean lossy) {
        this.extension = extension;
        this.mimeType = mimeType;
        this.lossy = lossy;
    }

    public String getExtension() {
        return extension;
    }

    public String getMimeType() {
        return mimeType;
    }

    public boolean isLossy() {
        return lossy;
    }

    /** Resolves a format from the {@code format} query parameter. */
    public static AudioFormat fromWireName(String wireName) {
        if (wireName == null) {
            return MP3_320;
        }
        String normalized = wireName.trim().toUpperCase().replace('-', '_');
        AudioFormat[] values = AudioFormat.values();
        for (int i = 0; i < values.length; i++) {
            if (values[i].name().equals(normalized)) {
                return values[i];
            }
        }
        throw new IllegalArgumentException("unsupported audio format: " + wireName);
    }
}
