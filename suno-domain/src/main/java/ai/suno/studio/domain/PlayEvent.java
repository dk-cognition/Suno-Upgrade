package ai.suno.studio.domain;

import java.io.Serializable;
import java.util.Date;

/**
 * A single playback of a track, as reported by the streaming edge.
 *
 * <p>Only plays longer than {@link #MONETIZABLE_SECONDS} count towards
 * royalties, mirroring the industry convention.</p>
 */
public class PlayEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final int MONETIZABLE_SECONDS = 30;

    private Long id;
    private String trackPublicId;
    private String listenerCountry;
    private int secondsPlayed;
    private boolean subscriberStream;
    private Date playedAt;

    public PlayEvent() {
    }

    public PlayEvent(String trackPublicId, int secondsPlayed, boolean subscriberStream, Date playedAt) {
        this.trackPublicId = trackPublicId;
        this.secondsPlayed = secondsPlayed;
        this.subscriberStream = subscriberStream;
        this.playedAt = playedAt == null ? null : new Date(playedAt.getTime());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTrackPublicId() {
        return trackPublicId;
    }

    public void setTrackPublicId(String trackPublicId) {
        this.trackPublicId = trackPublicId;
    }

    public String getListenerCountry() {
        return listenerCountry;
    }

    public void setListenerCountry(String listenerCountry) {
        this.listenerCountry = listenerCountry;
    }

    public int getSecondsPlayed() {
        return secondsPlayed;
    }

    public void setSecondsPlayed(int secondsPlayed) {
        this.secondsPlayed = secondsPlayed;
    }

    public boolean isSubscriberStream() {
        return subscriberStream;
    }

    public void setSubscriberStream(boolean subscriberStream) {
        this.subscriberStream = subscriberStream;
    }

    public Date getPlayedAt() {
        return playedAt == null ? null : new Date(playedAt.getTime());
    }

    public void setPlayedAt(Date playedAt) {
        this.playedAt = playedAt == null ? null : new Date(playedAt.getTime());
    }

    public boolean isMonetizable() {
        return subscriberStream && secondsPlayed >= MONETIZABLE_SECONDS;
    }
}
