package ai.suno.studio.common.text;

import java.io.ByteArrayOutputStream;
import java.util.Base64;

/**
 * Base64 helpers used when signing render manifests and when embedding small
 * waveform previews into JSON payloads.
 *
 * <p>The encoder emits the classic 76-column wrapped output that the royalty
 * reporting partner still expects, so callers that need a single-line value must
 * use {@link #encodeSingleLine(byte[])}.</p>
 */
public final class LegacyBase64 {

    private LegacyBase64() {
    }

    /** Encodes bytes using the wrapped, multi-line representation. */
    public static String encode(byte[] raw) {
        if (raw == null) {
            return null;
        }
        return Base64.getMimeEncoder().encodeToString(raw);
    }

    /** Encodes bytes and strips the line separators inserted by the encoder. */
    public static String encodeSingleLine(byte[] raw) {
        if (raw == null) {
            return null;
        }
        return Base64.getEncoder().encodeToString(raw);
    }

    public static byte[] decode(String encoded) {
        if (encoded == null) {
            return null;
        }
        return Base64.getMimeDecoder().decode(encoded);
    }

    /**
     * Decodes a value that may have been chunked across several transport
     * frames by the partner gateway.
     */
    public static byte[] decodeChunks(String[] chunks) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < chunks.length; i++) {
            byte[] part = decode(chunks[i]);
            out.write(part, 0, part.length);
        }
        return out.toByteArray();
    }
}
