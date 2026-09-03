package ai.suno.studio.domain.manifest;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlValue;

/**
 * One separated stem (vocals, drums, bass, other) inside a manifest.
 */
@XmlAccessorType(XmlAccessType.FIELD)
public class StemDescriptor {

    @XmlAttribute(name = "name")
    private String name;

    @XmlAttribute(name = "gainDb")
    private double gainDb;

    @XmlAttribute(name = "bytes")
    private long bytes;

    @XmlValue
    private String storageKey;

    public StemDescriptor() {
    }

    public StemDescriptor(String name, String storageKey, long bytes, double gainDb) {
        this.name = name;
        this.storageKey = storageKey;
        this.bytes = bytes;
        this.gainDb = gainDb;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getGainDb() {
        return gainDb;
    }

    public void setGainDb(double gainDb) {
        this.gainDb = gainDb;
    }

    public long getBytes() {
        return bytes;
    }

    public void setBytes(long bytes) {
        this.bytes = bytes;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }
}
