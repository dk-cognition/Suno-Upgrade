package ai.suno.studio.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * One line of a royalty statement: what a single track earned an artist for an
 * accounting day.
 */
public class RoyaltyLine implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Gross rate paid per monetizable stream, in the platform currency. */
    public static final BigDecimal RATE_PER_STREAM = new BigDecimal("0.0042");

    private String artistHandle;
    private String trackPublicId;
    private String trackTitle;
    private LicenseTier licenseTier;
    private long monetizableStreams;
    private long totalStreams;

    public RoyaltyLine() {
    }

    public RoyaltyLine(String artistHandle, String trackPublicId, LicenseTier licenseTier) {
        this.artistHandle = artistHandle;
        this.trackPublicId = trackPublicId;
        this.licenseTier = licenseTier;
    }

    public String getArtistHandle() {
        return artistHandle;
    }

    public void setArtistHandle(String artistHandle) {
        this.artistHandle = artistHandle;
    }

    public String getTrackPublicId() {
        return trackPublicId;
    }

    public void setTrackPublicId(String trackPublicId) {
        this.trackPublicId = trackPublicId;
    }

    public String getTrackTitle() {
        return trackTitle;
    }

    public void setTrackTitle(String trackTitle) {
        this.trackTitle = trackTitle;
    }

    public LicenseTier getLicenseTier() {
        return licenseTier;
    }

    public void setLicenseTier(LicenseTier licenseTier) {
        this.licenseTier = licenseTier;
    }

    public long getMonetizableStreams() {
        return monetizableStreams;
    }

    public long getTotalStreams() {
        return totalStreams;
    }

    public void record(PlayEvent event) {
        totalStreams++;
        if (event.isMonetizable()) {
            monetizableStreams++;
        }
    }

    public BigDecimal grossAmount() {
        return RATE_PER_STREAM.multiply(new BigDecimal(monetizableStreams)).setScale(4, RoundingMode.HALF_UP);
    }

    public BigDecimal artistAmount() {
        return grossAmount().multiply(licenseTier.creatorShare()).setScale(4, RoundingMode.HALF_UP);
    }

    public BigDecimal platformAmount() {
        return grossAmount().subtract(artistAmount()).setScale(4, RoundingMode.HALF_UP);
    }
}
