package ai.suno.studio.domain.manifest;

import java.io.File;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import javax.xml.transform.stream.StreamSource;

import ai.suno.studio.domain.GenerationJob;
import ai.suno.studio.domain.Track;

/**
 * Reads and writes {@link TrackManifest} documents.
 *
 * <p>The JAXB context is expensive to build, so a single instance is created per
 * marshaller and reused; {@link Marshaller} itself is not thread safe and is
 * therefore created per call.</p>
 */
public class ManifestMarshaller {

    private final JAXBContext context;

    public ManifestMarshaller() {
        try {
            this.context = JAXBContext.newInstance(TrackManifest.class, StemDescriptor.class);
        } catch (JAXBException e) {
            throw new IllegalStateException("cannot build the manifest JAXB context", e);
        }
    }

    public String toXml(TrackManifest manifest) {
        try {
            Marshaller marshaller = context.createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
            marshaller.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");
            StringWriter writer = new StringWriter();
            marshaller.marshal(manifest, writer);
            return writer.toString();
        } catch (JAXBException e) {
            throw new IllegalStateException("cannot marshal manifest " + manifest.getTrackId(), e);
        }
    }

    public void writeTo(TrackManifest manifest, File target) {
        try {
            Marshaller marshaller = context.createMarshaller();
            marshaller.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
            marshaller.marshal(manifest, target);
        } catch (JAXBException e) {
            throw new IllegalStateException("cannot write manifest to " + target.getAbsolutePath(), e);
        }
    }

    public TrackManifest fromXml(String xml) {
        try {
            Unmarshaller unmarshaller = context.createUnmarshaller();
            return (TrackManifest) unmarshaller.unmarshal(new StringReader(xml));
        } catch (JAXBException e) {
            throw new IllegalStateException("cannot parse track manifest", e);
        }
    }

    public TrackManifest fromStream(InputStream stream) {
        try {
            Unmarshaller unmarshaller = context.createUnmarshaller();
            return unmarshaller.unmarshal(new StreamSource(stream), TrackManifest.class).getValue();
        } catch (JAXBException e) {
            throw new IllegalStateException("cannot parse track manifest stream", e);
        }
    }

    /** Builds the manifest for a completed job. */
    public TrackManifest describe(GenerationJob job) {
        Track track = job.getResult();
        if (track == null) {
            throw new IllegalArgumentException("job " + job.getJobId() + " has no rendered track");
        }
        TrackManifest manifest = new TrackManifest();
        manifest.setTrackId(track.getPublicId());
        manifest.setTitle(track.getTitle());
        manifest.setArtistHandle(job.getArtist() == null ? null : job.getArtist().getHandle());
        manifest.setModelCheckpoint(job.getModelCheckpoint());
        manifest.setDurationSeconds(track.getDurationSeconds());
        manifest.setSampleRate(track.getSampleRate());
        manifest.setFingerprint(track.getFingerprint());
        manifest.setRenderedAt(job.getFinishedAt());
        if (job.getPrompt() != null) {
            manifest.setPrompt(job.getPrompt().getText());
            manifest.setStyleTags(job.getPrompt().getStyleTags());
            manifest.setSeed(job.getPrompt().getSeed());
        }
        return manifest;
    }
}
