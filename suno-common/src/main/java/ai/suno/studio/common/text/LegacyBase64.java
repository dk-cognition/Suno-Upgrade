package ai.suno.studio.common.text;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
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

    private static final byte[] LINE_SEPARATOR = "\n".getBytes(StandardCharsets.US_ASCII);

    private static final Base64.Encoder WRAPPED_ENCODER = Base64.getMimeEncoder(76, LINE_SEPARATOR);
    private static final Base64.Encoder SINGLE_LINE_ENCODER = Base64.getEncoder();
    private static final Base64.Decoder DECODER = Base64.getMimeDecoder();

    private LegacyBase64() {
    }

    /** Encodes bytes using the wrapped, multi-line representation. */
    public static String encode(byte[] raw) {
        if (raw == null) {
            return null;
        }
        return WRAPPED_ENCODER.encodeToString(raw) + "\n";
    }

    /** Encodes bytes as a single line without any line separators. */
    public static String encodeSingleLine(byte[] raw) {
        if (raw == null) {
            return null;
        }
        return SINGLE_LINE_ENCODER.encodeToString(raw);
    }

    public static byte[] decode(String encoded) {
        if (encoded == null) {
            return null;
        }
        try {
            return DECODER.decode(encoded);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("not valid base64: " + encoded, e);
        }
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
