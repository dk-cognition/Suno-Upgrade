package ai.suno.studio.common.hash;

import java.io.ByteArrayOutputStream;
import java.io.UnsupportedEncodingException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import ai.suno.studio.common.text.LegacyBase64;

/**
 * Content addressed identifiers for rendered audio.
 *
 * <p>A fingerprint is the SHA-1 of a coarse spectral summary of the waveform,
 * which lets us detect duplicate renders of the same prompt without storing the
 * PCM data twice. The value is also used as the CDN cache key.</p>
 */
public class AudioFingerprint {

    private static final int SUMMARY_BUCKETS = 64;

    private final String algorithm;

    public AudioFingerprint() {
        this("SHA-1");
    }

    public AudioFingerprint(String algorithm) {
        this.algorithm = algorithm;
    }

    public String fingerprint(short[] samples, int sampleRate) {
        byte[] summary = summarize(samples, sampleRate);
        return LegacyBase64.encodeSingleLine(digest(summary));
    }

    public String fingerprintText(String value) {
        try {
            return LegacyBase64.encodeSingleLine(digest(value.getBytes("UTF-8")));
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException("UTF-8 is always available", e);
        }
    }

    public byte[] digest(byte[] payload) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            digest.update(payload);
            return digest.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("digest unavailable: " + algorithm, e);
        }
    }

    /**
     * Reduces the waveform to a fixed number of RMS buckets so that small
     * encoder differences do not change the fingerprint.
     */
    byte[] summarize(short[] samples, int sampleRate) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (samples == null || samples.length == 0) {
            return out.toByteArray();
        }
        int bucketSize = Math.max(1, samples.length / SUMMARY_BUCKETS);
        for (int bucket = 0; bucket < SUMMARY_BUCKETS; bucket++) {
            long accumulator = 0L;
            int counted = 0;
            for (int i = bucket * bucketSize; i < (bucket + 1) * bucketSize && i < samples.length; i++) {
                accumulator += (long) samples[i] * (long) samples[i];
                counted++;
            }
            int rms = counted == 0 ? 0 : (int) Math.sqrt((double) (accumulator / counted));
            out.write((rms >> 8) & 0xFF);
            out.write(rms & 0xFF);
        }
        out.write((sampleRate >> 8) & 0xFF);
        out.write(sampleRate & 0xFF);
        return out.toByteArray();
    }
}
