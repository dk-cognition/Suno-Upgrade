package ai.suno.studio.domain;

import java.io.Serializable;
import java.util.Date;

import org.apache.commons.lang.builder.EqualsBuilder;
import org.apache.commons.lang.builder.HashCodeBuilder;
import org.apache.commons.lang.builder.ToStringBuilder;

/**
 * A creator account that owns prompts and generated tracks.
 */
public class Artist implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String handle;
    private String displayName;
    private String email;
    private LicenseTier licenseTier = LicenseTier.FREE;
    private Date createdAt;
    private boolean suspended;

    public Artist() {
    }

    public Artist(String handle, String displayName, LicenseTier licenseTier) {
        this.handle = handle;
        this.displayName = displayName;
        this.licenseTier = licenseTier;
        this.createdAt = new Date();
    }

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
        return createdAt == null ? null : new Date(createdAt.getTime());
    }

    public void setCreatedAt(Date createdAt) {
        this.createdAt = createdAt == null ? null : new Date(createdAt.getTime());
    }

    public boolean isSuspended() {
        return suspended;
    }

    public void setSuspended(boolean suspended) {
        this.suspended = suspended;
    }

    public boolean canGenerate() {
        return !suspended;
    }

    public boolean canRequestStems(int requestedStems) {
        return canGenerate() && requestedStems <= licenseTier.getMaxStems();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Artist)) {
            return false;
        }
        Artist that = (Artist) other;
        return new EqualsBuilder().append(handle, that.handle).isEquals();
    }

    @Override
    public int hashCode() {
        return new HashCodeBuilder(17, 37).append(handle).toHashCode();
    }

    @Override
    public String toString() {
        return new ToStringBuilder(this)
                .append("handle", handle)
                .append("licenseTier", licenseTier)
                .append("suspended", suspended)
                .toString();
    }
}
