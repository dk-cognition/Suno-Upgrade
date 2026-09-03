package ai.suno.studio.persistence.entity;

import java.io.Serializable;
import java.util.Date;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.LicenseTier;

/**
 * {@code artist} table mapping.
 */
@Entity
@Table(name = "artist")
public class ArtistEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "artist_id")
    private Long id;

    @Column(name = "handle", nullable = false, unique = true, length = 64)
    private String handle;

    @Column(name = "display_name", length = 128)
    private String displayName;

    @Column(name = "email", length = 256)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "license_tier", nullable = false, length = 32)
    private LicenseTier licenseTier = LicenseTier.FREE;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "created_at")
    private Date createdAt;

    @Column(name = "suspended", nullable = false)
    private boolean suspended;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getHandle() {
        return handle;
    }

    public void setHandle(String handle) {
        this.handle = handle;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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

    public boolean isSuspended() {
        return suspended;
    }

    public void setSuspended(boolean suspended) {
        this.suspended = suspended;
    }

    public Artist toDomain() {
        Artist artist = new Artist(handle, displayName, licenseTier);
        artist.setId(id);
        artist.setEmail(email);
        artist.setCreatedAt(createdAt);
        artist.setSuspended(suspended);
        return artist;
    }

    public static ArtistEntity fromDomain(Artist artist) {
        ArtistEntity entity = new ArtistEntity();
        entity.setId(artist.getId());
        entity.setHandle(artist.getHandle());
        entity.setDisplayName(artist.getDisplayName());
        entity.setEmail(artist.getEmail());
        entity.setLicenseTier(artist.getLicenseTier());
        entity.setCreatedAt(artist.getCreatedAt() == null ? new Date() : artist.getCreatedAt());
        entity.setSuspended(artist.isSuspended());
        return entity;
    }
}
