package ai.suno.studio.api.web.dto;

import java.util.ArrayList;
import java.util.List;

import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.Track;

/**
 * Response view of a catalog track.
 */
public class TrackResponse {

    private String trackId;
    private String title;
    private String artistHandle;
    private String prompt;
    private List<String> styleTags = new ArrayList<String>();
    private String format;
    private String mimeType;
    private int durationSeconds;
    private int sampleRate;
    private long estimatedBytes;
    private long playCount;
    private String fingerprint;
    private String downloadFileName;
    private String createdAt;

    public static TrackResponse from(Track track) {
        TrackResponse response = new TrackResponse();
        response.trackId = track.getPublicId();
        response.title = track.getTitle();
        response.artistHandle = track.getArtist() == null ? null : track.getArtist().getHandle();
        response.format = track.getFormat().name();
        response.mimeType = track.getFormat().getMimeType();
        response.durationSeconds = track.getDurationSeconds();
        response.sampleRate = track.getSampleRate();
        response.estimatedBytes = track.estimatedBytes();
        response.playCount = track.getPlayCount();
        response.fingerprint = track.getFingerprint();
        response.downloadFileName = track.downloadFileName();
        response.createdAt = track.getCreatedAt() == null
                ? null
                : LegacyDates.formatPartnerTimestamp(track.getCreatedAt());
        if (track.getPrompt() != null) {
            response.prompt = track.getPrompt().getText();
            response.styleTags = new ArrayList<String>(track.getPrompt().getStyleTags());
        }
        return response;
    }

    public static List<TrackResponse> from(List<Track> tracks) {
        List<TrackResponse> responses = new ArrayList<TrackResponse>();
        for (int i = 0; i < tracks.size(); i++) {
            responses.add(from(tracks.get(i)));
        }
        return responses;
    }

    public String getTrackId() {
        return trackId;
    }

    public String getTitle() {
        return title;
    }

    public String getArtistHandle() {
        return artistHandle;
    }

    public String getPrompt() {
        return prompt;
    }

    public List<String> getStyleTags() {
        return styleTags;
    }

    public String getFormat() {
        return format;
    }

    public String getMimeType() {
        return mimeType;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public long getEstimatedBytes() {
        return estimatedBytes;
    }

    public long getPlayCount() {
        return playCount;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public String getDownloadFileName() {
        return downloadFileName;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
