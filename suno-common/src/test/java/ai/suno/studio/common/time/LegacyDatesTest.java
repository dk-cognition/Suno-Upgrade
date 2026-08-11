package ai.suno.studio.common.time;

import static org.junit.Assert.assertEquals;

import java.util.Date;

import org.junit.Test;

public class LegacyDatesTest {

    @Test
    public void roundTripsPartnerTimestamps() {
        Date parsed = LegacyDates.parsePartnerTimestamp("20180914T131500Z");
        assertEquals("20180914T131500Z", LegacyDates.formatPartnerTimestamp(parsed));
    }

    @Test
    public void truncatesToMidnightUtc() {
        Date instant = LegacyDates.parsePartnerTimestamp("20180914T131500Z");
        assertEquals("20180914T000000Z", LegacyDates.formatPartnerTimestamp(LegacyDates.startOfDayUtc(instant)));
    }

    @Test
    public void royaltyWindowCoversOneDay() {
        Date day = LegacyDates.parsePartnerTimestamp("20180914T131500Z");
        Date[] window = LegacyDates.royaltyWindow(day);
        assertEquals("20180914T000000Z", LegacyDates.formatPartnerTimestamp(window[0]));
        assertEquals("20180915T000000Z", LegacyDates.formatPartnerTimestamp(window[1]));
    }

    @Test
    public void formatsReportDate() {
        Date day = LegacyDates.parsePartnerTimestamp("20180914T131500Z");
        assertEquals("2018-09-14", LegacyDates.formatReportDate(day));
    }

    @Test
    public void formatsRenderDuration() {
        assertEquals("00:03:12", LegacyDates.formatRenderDuration(192000L));
        assertEquals("01:00:00", LegacyDates.formatRenderDuration(3600000L));
    }

    @Test
    public void convertsBetweenDateAndJoda() {
        Date day = LegacyDates.parsePartnerTimestamp("20180914T131500Z");
        assertEquals("2018-09-14", LegacyDates.toJodaLocalDate(day).toString());
        assertEquals("20180914T000000Z",
                LegacyDates.formatPartnerTimestamp(LegacyDates.toDate(LegacyDates.toJodaLocalDate(day))));
    }
}
