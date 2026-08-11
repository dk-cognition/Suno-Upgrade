package ai.suno.studio.domain;

import static org.junit.Assert.assertEquals;

import java.util.Date;

import org.junit.Test;

public class RoyaltyLineTest {

    @Test
    public void onlyMonetizableStreamsEarn() {
        RoyaltyLine line = new RoyaltyLine("nightcoder", "trk_1", LicenseTier.CREATOR);
        line.record(new PlayEvent("trk_1", 45, true, new Date()));
        line.record(new PlayEvent("trk_1", 12, true, new Date()));
        line.record(new PlayEvent("trk_1", 300, false, new Date()));

        assertEquals(3L, line.getTotalStreams());
        assertEquals(1L, line.getMonetizableStreams());
        assertEquals("0.0042", line.grossAmount().toPlainString());
        assertEquals("0.0021", line.artistAmount().toPlainString());
        assertEquals("0.0021", line.platformAmount().toPlainString());
    }

    @Test
    public void enterpriseTierKeepsMoreOfTheGross() {
        RoyaltyLine line = new RoyaltyLine("label", "trk_2", LicenseTier.ENTERPRISE);
        for (int i = 0; i < 1000; i++) {
            line.record(new PlayEvent("trk_2", 60, true, new Date()));
        }
        assertEquals("4.2000", line.grossAmount().toPlainString());
        assertEquals("3.3600", line.artistAmount().toPlainString());
    }

    @Test
    public void freeTierEarnsNothing() {
        RoyaltyLine line = new RoyaltyLine("casual", "trk_3", LicenseTier.FREE);
        line.record(new PlayEvent("trk_3", 60, true, new Date()));
        assertEquals("0.0000", line.artistAmount().toPlainString());
    }
}
