package ai.suno.studio.common.hash;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import ai.suno.studio.common.text.LegacyBase64;
import org.junit.Test;

public class AudioFingerprintTest {

    private final AudioFingerprint fingerprint = new AudioFingerprint();

    @Test
    public void sameWaveformYieldsSameFingerprint() {
        short[] samples = sine(4096, 0.5d);
        assertEquals(fingerprint.fingerprint(samples, 44100), fingerprint.fingerprint(sine(4096, 0.5d), 44100));
    }

    @Test
    public void differentAmplitudeYieldsDifferentFingerprint() {
        String quiet = fingerprint.fingerprint(sine(4096, 0.1d), 44100);
        String loud = fingerprint.fingerprint(sine(4096, 0.9d), 44100);
        assertFalse(quiet.equals(loud));
    }

    @Test
    public void sampleRateIsPartOfTheSummary() {
        assertFalse(fingerprint.fingerprint(sine(4096, 0.5d), 44100)
                .equals(fingerprint.fingerprint(sine(4096, 0.5d), 48000)));
    }

    @Test
    public void fingerprintIsSingleLineBase64() {
        String value = fingerprint.fingerprintText("synthwave, neon drive");
        assertFalse(value.contains("\n"));
        assertEquals(20, LegacyBase64.decode(value).length);
    }

    @Test
    public void emptyWaveformIsStillFingerprintable() {
        assertTrue(fingerprint.fingerprint(new short[0], 44100).length() > 0);
    }

    private static short[] sine(int length, double amplitude) {
        short[] samples = new short[length];
        for (int i = 0; i < length; i++) {
            samples[i] = (short) (Math.sin(i / 32.0d) * amplitude * Short.MAX_VALUE);
        }
        return samples;
    }
}
