package ai.suno.studio.common.time;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.TimeZone;

import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.joda.time.Duration;
import org.joda.time.LocalDate;
import org.joda.time.format.DateTimeFormat;
import org.joda.time.format.DateTimeFormatter;

/**
 * Date and time helpers shared by the catalog, the generation pipeline and the
 * nightly batch jobs.
 *
 * <p>Two representations are in play across the platform: {@link Date} for
 * anything that touches Hibernate or the SOAP partner contracts, and Joda-Time
 * for the reporting windows. Conversions live here so the rest of the codebase
 * does not have to care.</p>
 */
public final class LegacyDates {

    /** Wire format used by the royalty reporting partner. */
    public static final String PARTNER_TIMESTAMP_PATTERN = "yyyyMMdd'T'HHmmss'Z'";

    /** Format used in generated report file names. */
    public static final String REPORT_DATE_PATTERN = "yyyy-MM-dd";

    /**
     * Shared formatter. Callers must synchronise on it: SimpleDateFormat keeps
     * mutable parsing state in fields.
     */
    private static final SimpleDateFormat PARTNER_FORMAT =
            new SimpleDateFormat(PARTNER_TIMESTAMP_PATTERN);

    private static final DateTimeFormatter REPORT_FORMAT =
            DateTimeFormat.forPattern(REPORT_DATE_PATTERN).withZoneUTC();

    static {
        PARTNER_FORMAT.setTimeZone(TimeZone.getTimeZone("UTC"));
        PARTNER_FORMAT.setLenient(false);
    }

    private LegacyDates() {
    }

    public static String formatPartnerTimestamp(Date instant) {
        if (instant == null) {
            return null;
        }
        synchronized (PARTNER_FORMAT) {
            return PARTNER_FORMAT.format(instant);
        }
    }

    public static Date parsePartnerTimestamp(String value) {
        if (value == null || value.length() == 0) {
            return null;
        }
        synchronized (PARTNER_FORMAT) {
            try {
                return PARTNER_FORMAT.parse(value);
            } catch (ParseException e) {
                throw new IllegalArgumentException("unparseable partner timestamp: " + value, e);
            }
        }
    }

    /** Truncates to midnight UTC using the calendar API Hibernate hands us. */
    public static Date startOfDayUtc(Date instant) {
        Calendar calendar = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        calendar.setTime(instant);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    public static Date plusDays(Date instant, int days) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        calendar.setTime(instant);
        calendar.add(Calendar.DAY_OF_MONTH, days);
        return calendar.getTime();
    }

    /** Inclusive/exclusive royalty window for the given accounting day. */
    public static Date[] royaltyWindow(Date accountingDay) {
        Date from = startOfDayUtc(accountingDay);
        Date to = plusDays(from, 1);
        return new Date[] { from, to };
    }

    public static String formatReportDate(Date instant) {
        return REPORT_FORMAT.print(new DateTime(instant, DateTimeZone.UTC));
    }

    public static LocalDate toJodaLocalDate(Date instant) {
        return new DateTime(instant, DateTimeZone.UTC).toLocalDate();
    }

    public static Date toDate(LocalDate localDate) {
        return localDate.toDateTimeAtStartOfDay(DateTimeZone.UTC).toDate();
    }

    /** Human readable render duration, e.g. {@code 00:03:12}. */
    public static String formatRenderDuration(long millis) {
        Duration duration = new Duration(millis);
        long hours = duration.getStandardHours();
        long minutes = duration.getStandardMinutes() % 60;
        long seconds = duration.getStandardSeconds() % 60;
        StringBuffer out = new StringBuffer();
        appendPadded(out, hours);
        out.append(':');
        appendPadded(out, minutes);
        out.append(':');
        appendPadded(out, seconds);
        return out.toString();
    }

    private static void appendPadded(StringBuffer out, long value) {
        if (value < 10) {
            out.append('0');
        }
        out.append(value);
    }
}
