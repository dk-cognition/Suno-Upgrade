package ai.suno.studio.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

import ai.suno.studio.domain.PlayEvent;

/**
 * {@code play_event} table mapping. Rows are written by the streaming edge and
 * rolled up nightly by the batch tier.
 */
@Entity
@Table(name = "play_event", indexes = {
        @Index(name = "ix_play_event_track_day", columnList = "track_public_id,played_at")
})
public class PlayEventEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "play_event_id")
    private Long id;

    @Column(name = "track_public_id", nullable = false, length = 40)
    private String trackPublicId;

    @Column(name = "listener_country", length = 2)
    private String listenerCountry;

    @Column(name = "seconds_played", nullable = false)
    private int secondsPlayed;

    @Column(name = "subscriber_stream", nullable = false)
    private boolean subscriberStream;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "played_at", nullable = false)
    private Date playedAt;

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
        return playedAt;
    }

    public void setPlayedAt(Date playedAt) {
        this.playedAt = playedAt;
    }

    public PlayEvent toDomain() {
        PlayEvent event = new PlayEvent(trackPublicId, secondsPlayed, subscriberStream, playedAt);
        event.setId(id);
        event.setListenerCountry(listenerCountry);
        return event;
    }

    public static PlayEventEntity fromDomain(PlayEvent event) {
        PlayEventEntity entity = new PlayEventEntity();
        entity.setId(event.getId());
        entity.setTrackPublicId(event.getTrackPublicId());
        entity.setListenerCountry(event.getListenerCountry());
        entity.setSecondsPlayed(event.getSecondsPlayed());
        entity.setSubscriberStream(event.isSubscriberStream());
        entity.setPlayedAt(event.getPlayedAt() == null ? new Date() : event.getPlayedAt());
        return entity;
    }
}
