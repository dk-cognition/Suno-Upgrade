package ai.suno.studio.persistence;

import java.util.Date;
import java.util.List;

import org.apache.log4j.Logger;
import org.hibernate.SessionFactory;

import ai.suno.studio.domain.Artist;
import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.JobStatus;
import ai.suno.studio.domain.Prompt;
import ai.suno.studio.domain.Track;
import ai.suno.studio.persistence.dao.ArtistDao;
import ai.suno.studio.persistence.dao.GenerationJobDao;
import ai.suno.studio.persistence.dao.PlayEventDao;
import ai.suno.studio.persistence.dao.TrackDao;
import ai.suno.studio.persistence.entity.ArtistEntity;
import ai.suno.studio.persistence.entity.GenerationJobEntity;
import ai.suno.studio.persistence.entity.TrackEntity;

/**
 * Facade over the DAOs that speaks the domain model.
 *
 * <p>The API and batch tiers depend on this class rather than on Hibernate
 * types, so entity-to-domain conversion happens in exactly one place.</p>
 */
public class CatalogRepository {

    private static final Logger LOG = Logger.getLogger(CatalogRepository.class);

    private final ArtistDao artistDao;
    private final TrackDao trackDao;
    private final GenerationJobDao jobDao;
    private final PlayEventDao playEventDao;

    public CatalogRepository(SessionFactory sessionFactory) {
        this.artistDao = new ArtistDao(sessionFactory);
        this.trackDao = new TrackDao(sessionFactory);
        this.jobDao = new GenerationJobDao(sessionFactory);
        this.playEventDao = new PlayEventDao(sessionFactory);
    }

    public ArtistDao artists() {
        return artistDao;
    }

    public TrackDao tracks() {
        return trackDao;
    }

    public GenerationJobDao jobs() {
        return jobDao;
    }

    public PlayEventDao playEvents() {
        return playEventDao;
    }

    public Artist saveArtist(Artist artist) {
        ArtistEntity existing = artistDao.findByHandle(artist.getHandle());
        ArtistEntity entity = ArtistEntity.fromDomain(artist);
        if (existing != null) {
            entity.setId(existing.getId());
        }
        return artistDao.save(entity).toDomain();
    }

    public Artist findArtist(String handle) {
        ArtistEntity entity = artistDao.findByHandle(handle);
        return entity == null ? null : entity.toDomain();
    }

    public Track saveTrack(Track track) {
        ArtistEntity artist = track.getArtist() == null
                ? null
                : artistDao.findByHandle(track.getArtist().getHandle());
        TrackEntity existing = trackDao.findByPublicId(track.getPublicId());
        TrackEntity entity = TrackEntity.fromDomain(track, artist);
        if (existing != null) {
            entity.setId(existing.getId());
        }
        return trackDao.save(entity).toDomain();
    }

    public Track findTrack(String publicId) {
        TrackEntity entity = trackDao.findByPublicId(publicId);
        return entity == null ? null : entity.toDomain();
    }

    /** Returns an existing track with the same audio, if we already rendered it. */
    public Track findDuplicate(String fingerprint) {
        TrackEntity entity = trackDao.findByFingerprint(fingerprint);
        if (entity != null) {
            LOG.info("fingerprint " + fingerprint + " already rendered as " + entity.getPublicId());
        }
        return entity == null ? null : entity.toDomain();
    }

    public List<Track> listArtistCatalog(String handle) {
        return trackDao.toDomain(trackDao.findByArtistHandle(handle));
    }

    public List<Track> listTrending(Date since, int limit) {
        return trackDao.toDomain(trackDao.findTrending(since, limit));
    }

    public GenerationJob enqueue(GenerationJob job) {
        ArtistEntity artist = job.getArtist() == null
                ? null
                : artistDao.findByHandle(job.getArtist().getHandle());
        GenerationJobEntity entity = new GenerationJobEntity();
        entity.setJobId(job.getJobId());
        entity.setArtist(artist);
        entity.setStatus(JobStatus.QUEUED);
        entity.setModelCheckpoint(job.getModelCheckpoint());
        entity.setRequestedStems(job.getRequestedStems());
        entity.setRequestedFormat(job.getRequestedFormat());
        entity.setSubmittedAt(job.getSubmittedAt() == null ? new Date() : job.getSubmittedAt());
        Prompt prompt = job.getPrompt();
        if (prompt != null) {
            entity.setPromptText(prompt.getText());
            entity.setStyleTags(prompt.styleTagsAsCsv());
            entity.setLyrics(prompt.getLyrics());
            entity.setSeed(prompt.getSeed());
        }
        jobDao.save(entity);
        return job;
    }

    public long queueDepth() {
        return jobDao.countQueued();
    }
}
