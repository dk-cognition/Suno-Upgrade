package ai.suno.studio.domain;

import java.math.BigDecimal;

/**
 * Commercial terms attached to a generated track.
 */
public enum LicenseTier {

    FREE(new BigDecimal("0.00"), false, 2),
    CREATOR(new BigDecimal("10.00"), true, 10),
    STUDIO(new BigDecimal("30.00"), true, 32),
    ENTERPRISE(new BigDecimal("250.00"), true, 128);

    private final BigDecimal monthlyPrice;
    private final boolean commercialUseAllowed;
    private final int maxStems;

    private LicenseTier(BigDecimal monthlyPrice, boolean commercialUseAllowed, int maxStems) {
        this.monthlyPrice = monthlyPrice;
        this.commercialUseAllowed = commercialUseAllowed;
        this.maxStems = maxStems;
    }

    public BigDecimal getMonthlyPrice() {
        return monthlyPrice;
    }

    public boolean isCommercialUseAllowed() {
        return commercialUseAllowed;
    }

    public int getMaxStems() {
        return maxStems;
    }

    /** Royalty split paid to the creator for a paid stream. */
    public BigDecimal creatorShare() {
        switch (this) {
            case FREE:
                return new BigDecimal("0.00");
            case CREATOR:
                return new BigDecimal("0.50");
            case STUDIO:
                return new BigDecimal("0.65");
            default:
                return new BigDecimal("0.80");
        }
    }
}
