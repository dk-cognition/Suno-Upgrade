package ai.suno.studio.batch.royalty;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Date;
import java.util.List;

import org.apache.commons.io.FileUtils;
import org.apache.log4j.Logger;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;

import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.RoyaltyLine;

/**
 * Writes royalty statements as pipe separated files.
 *
 * <p>Finance loads these into the ledger, and the same file is archived for the
 * seven year audit window. The layout has not changed since 2014:</p>
 *
 * <pre>
 * H|yyyy-MM-dd|line-count|gross-total|artist-total|generatedAt(UTC ISO-8601)
 * D|artistHandle|trackId|title|tier|monetizableStreams|totalStreams|gross|artistAmount
 * T|checksum
 * </pre>
 */
public class RoyaltyStatementWriter {

    private static final Logger LOG = Logger.getLogger(RoyaltyStatementWriter.class);

    public static final String DELIMITER = "|";

    private final File outputDirectory;

    public RoyaltyStatementWriter(File outputDirectory) {
        this.outputDirectory = outputDirectory;
    }

    public File write(Date accountingDay, List<RoyaltyLine> lines) {
        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
            throw new IllegalStateException("cannot create " + outputDirectory.getAbsolutePath());
        }
        File target = new File(outputDirectory, fileName(accountingDay));
        PrintWriter writer = null;
        try {
            writer = new PrintWriter(target, "UTF-8");
            writeHeader(writer, accountingDay, lines);
            long checksum = 0L;
            for (int i = 0; i < lines.size(); i++) {
                checksum += writeDetail(writer, lines.get(i));
            }
            writer.println("T" + DELIMITER + checksum);
            writer.flush();
            LOG.info("wrote " + lines.size() + " royalty lines to " + target.getAbsolutePath());
            return target;
        } catch (IOException e) {
            throw new IllegalStateException("cannot write " + target.getAbsolutePath(), e);
        } finally {
            if (writer != null) {
                writer.close();
            }
        }
    }

    /** {@code royalty-statement-2018-09-14.psv} */
    public String fileName(Date accountingDay) {
        return "royalty-statement-" + LegacyDates.formatReportDate(accountingDay) + ".psv";
    }

    private void writeHeader(PrintWriter writer, Date accountingDay, List<RoyaltyLine> lines) {
        StringBuffer header = new StringBuffer("H");
        header.append(DELIMITER).append(LegacyDates.formatReportDate(accountingDay));
        header.append(DELIMITER).append(lines.size());
        header.append(DELIMITER).append(RoyaltyCalculator.totalGrossAmount(lines).toPlainString());
        header.append(DELIMITER).append(RoyaltyCalculator.totalArtistAmount(lines).toPlainString());
        header.append(DELIMITER).append(new DateTime(DateTimeZone.UTC).toString());
        writer.println(header.toString());
    }

    private long writeDetail(PrintWriter writer, RoyaltyLine line) {
        StringBuffer detail = new StringBuffer("D");
        detail.append(DELIMITER).append(line.getArtistHandle());
        detail.append(DELIMITER).append(line.getTrackPublicId());
        detail.append(DELIMITER).append(line.getTrackTitle() == null ? "" : sanitize(line.getTrackTitle()));
        detail.append(DELIMITER).append(line.getLicenseTier().name());
        detail.append(DELIMITER).append(line.getMonetizableStreams());
        detail.append(DELIMITER).append(line.getTotalStreams());
        detail.append(DELIMITER).append(line.grossAmount().toPlainString());
        detail.append(DELIMITER).append(line.artistAmount().toPlainString());
        writer.println(detail.toString());
        return line.getMonetizableStreams();
    }

    /** Titles are free text, so the delimiter has to go. */
    private String sanitize(String value) {
        return value.replace(DELIMITER, "/").replace('\n', ' ').replace('\r', ' ');
    }

    /** Deletes statements older than the retention window. */
    public int purgeOlderThan(Date cutoff) {
        File[] files = outputDirectory.listFiles();
        if (files == null) {
            return 0;
        }
        int deleted = 0;
        for (int i = 0; i < files.length; i++) {
            if (files[i].lastModified() < cutoff.getTime()) {
                if (FileUtils.deleteQuietly(files[i])) {
                    deleted++;
                }
            }
        }
        return deleted;
    }
}
