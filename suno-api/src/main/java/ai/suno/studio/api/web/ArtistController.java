package ai.suno.studio.api.web;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.LicenseTier;
import ai.suno.studio.persistence.CatalogRepository;
import ai.suno.studio.persistence.entity.ArtistEntity;

/**
 * Artist account endpoints.
 */
@RestController
@RequestMapping("/v1/artists")
public class ArtistController {

    private final CatalogRepository repository;

    @Autowired
    public ArtistController(CatalogRepository repository) {
        this.repository = repository;
    }

    @RequestMapping(value = "/{handle}", method = RequestMethod.GET)
    public ResponseEntity<Artist> get(@PathVariable("handle") String handle) {
        Artist artist = repository.findArtist(handle);
        if (artist == null) {
            return new ResponseEntity<Artist>(HttpStatus.NOT_FOUND);
        }
        return new ResponseEntity<Artist>(artist, HttpStatus.OK);
    }

    @RequestMapping(method = RequestMethod.POST)
    public ResponseEntity<Artist> create(@RequestBody Artist artist) {
        if (artist.getHandle() == null || artist.getHandle().trim().length() == 0) {
            throw new IllegalArgumentException("handle is required");
        }
        return new ResponseEntity<Artist>(repository.saveArtist(artist), HttpStatus.CREATED);
    }

    @RequestMapping(value = "/{handle}/tier", method = RequestMethod.POST)
    public Artist changeTier(@PathVariable("handle") String handle, @RequestParam("tier") String tier) {
        Artist artist = repository.findArtist(handle);
        if (artist == null) {
            throw new IllegalArgumentException("unknown artist: " + handle);
        }
        artist.setLicenseTier(LicenseTier.valueOf(tier.toUpperCase()));
        return repository.saveArtist(artist);
    }

    @RequestMapping(method = RequestMethod.GET)
    public List<Artist> search(@RequestParam("q") String query) {
        List<ArtistEntity> entities = repository.artists().searchByDisplayName(query);
        List<Artist> artists = new ArrayList<Artist>();
        for (int i = 0; i < entities.size(); i++) {
            artists.add(entities.get(i).toDomain());
        }
        return artists;
    }
}
