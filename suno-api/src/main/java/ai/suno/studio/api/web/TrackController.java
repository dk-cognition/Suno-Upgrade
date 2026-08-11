package ai.suno.studio.api.web;

import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ai.suno.studio.api.web.dto.TrackResponse;
import ai.suno.studio.common.time.LegacyDates;
import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.entity.TrackEntity;

/**
 * Read-only catalog endpoints plus the play-count ingest used by the streaming
 * edge.
 */
@RestController
@RequestMapping("/v1/tracks")
public class TrackController {

    private final CatalogRepository repository;

    @Autowired
    public TrackController(CatalogRepository repository) {
        this.repository = repository;
    }

    @RequestMapping(value = "/{trackId}", method = RequestMethod.GET)
    public ResponseEntity<TrackResponse> get(@PathVariable("trackId") String trackId) {
        Track track = repository.findTrack(trackId);
        if (track == null) {
            return new ResponseEntity<TrackResponse>(HttpStatus.NOT_FOUND);
        }
        return new ResponseEntity<TrackResponse>(TrackResponse.from(track), HttpStatus.OK);
    }

    @RequestMapping(method = RequestMethod.GET)
    public List<TrackResponse> listByArtist(@RequestParam("artist") String artistHandle) {
        return TrackResponse.from(repository.listArtistCatalog(artistHandle));
    }

    @RequestMapping(value = "/trending", method = RequestMethod.GET)
    public List<TrackResponse> trending(
            @RequestParam(value = "days", defaultValue = "7") int days,
            @RequestParam(value = "limit", defaultValue = "20") int limit) {
        Date since = LegacyDates.plusDays(new Date(), -Math.abs(days));
        return TrackResponse.from(repository.listTrending(since, limit));
    }

    @RequestMapping(value = "/search", method = RequestMethod.GET)
    public List<TrackResponse> search(@RequestParam("styleTag") String styleTag) {
        List<TrackEntity> entities = repository.tracks().searchByStyleTag(styleTag);
        return TrackResponse.from(repository.tracks().toDomain(entities));
    }

    @RequestMapping(value = "/{trackId}/plays", method = RequestMethod.POST)
    public ResponseEntity<Long> recordPlays(@PathVariable("trackId") String trackId,
                                            @RequestParam(value = "count", defaultValue = "1") long count) {
        int updated = repository.tracks().incrementPlayCount(trackId, count);
        if (updated == 0) {
            return new ResponseEntity<Long>(HttpStatus.NOT_FOUND);
        }
        Track track = repository.findTrack(trackId);
        return new ResponseEntity<Long>(Long.valueOf(track.getPlayCount()), HttpStatus.OK);
    }
}
