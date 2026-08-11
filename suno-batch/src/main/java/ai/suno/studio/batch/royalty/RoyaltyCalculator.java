package ai.suno.studio.batch.royalty;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;

import org.apache.log4j.Logger;

import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.PlayEvent;
import ai.suno.studio.domain.RoyaltyLine;
import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.entity.PlayEventEntity;

/**
 * Turns a day of play events into royalty statement lines.
 *
 * <p>A line is produced per track that saw at least one play. Tracks whose owner
 * is on the free tier still appear on the statement with a zero artist amount,
 * because the collecting society expects the full play census.</p>
 */
public class RoyaltyCalculator {

    private static final Logger LOG = Logger.getLogger(RoyaltyCalculator.class);

    private final CatalogRepository repository;

    public RoyaltyCalculator(CatalogRepository repository) {
        this.repository = repository;
    }

    public List<RoyaltyLine> calculate(Date accountingDay) {
        Date[] window = LegacyDates.royaltyWindow(accountingDay);
        List<PlayEventEntity> events = repository.playEvents().findForDay(window[0], window[1]);
        LOG.info("calculating royalties for " + LegacyDates.formatReportDate(accountingDay)
                + " from " + events.size() + " play events");

        List<RoyaltyLine> lines = new ArrayList<RoyaltyLine>();
        Iterator<PlayEventEntity> it = events.iterator();
        while (it.hasNext()) {
            PlayEvent event = it.next().toDomain();
            RoyaltyLine line = findOrCreateLine(lines, event.getTrackPublicId());
            if (line != null) {
                line.record(event);
            }
        }
        return lines;
    }

    private RoyaltyLine findOrCreateLine(List<RoyaltyLine> lines, String trackPublicId) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).getTrackPublicId().equals(trackPublicId)) {
                return lines.get(i);
            }
        }
        Track track = repository.findTrack(trackPublicId);
        if (track == null) {
            LOG.warn("play event for unknown track " + trackPublicId + "; skipping");
            return null;
        }
        RoyaltyLine line = new RoyaltyLine(
                track.getArtist() == null ? "unknown" : track.getArtist().getHandle(),
                trackPublicId,
                track.getLicenseTier());
        line.setTrackTitle(track.getTitle());
        lines.add(line);
        return line;
    }

    public static BigDecimal totalArtistAmount(List<RoyaltyLine> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < lines.size(); i++) {
            total = total.add(lines.get(i).artistAmount());
        }
        return total;
    }

    public static BigDecimal totalGrossAmount(List<RoyaltyLine> lines) {
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < lines.size(); i++) {
            total = total.add(lines.get(i).grossAmount());
        }
        return total;
    }
}
