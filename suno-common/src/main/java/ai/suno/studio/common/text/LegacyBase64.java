package ai.suno.studio.common.text;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import sun.misc.BASE64Decoder;
import sun.misc.BASE64Encoder;

/**
 * Base64 helpers used when signing render manifests and when embedding small
 * waveform previews into JSON payloads.
 *
 * <p>The encoder emits the classic 76-column wrapped output that the royalty
 * reporting partner still expects, so callers that need a single-line value must
 * use {@link #encodeSingleLine(byte[])}.</p>
 */
public final class LegacyBase64 {

    private static final BASE64Encoder ENCODER = new BASE64Encoder();
    private static final BASE64Decoder DECODER = new BASE64Decoder();

    private LegacyBase64() {
    }

    /** Encodes bytes using the wrapped, multi-line representation. */
    public static String encode(byte[] raw) {
        if (raw == null) {
            return null;
        }
        synchronized (ENCODER) {
            return ENCODER.encode(raw);
        }
    }

    /** Encodes bytes and strips the line separators inserted by the encoder. */
    public static String encodeSingleLine(byte[] raw) {
        String encoded = encode(raw);
        if (encoded == null) {
            return null;
        }
        StringBuffer buffer = new StringBuffer(encoded.length());
        for (int i = 0; i < encoded.length(); i++) {
            char c = encoded.charAt(i);
            if (c != '\r' && c != '\n') {
                buffer.append(c);
            }
        }
        return buffer.toString();
    }

    public static byte[] decode(String encoded) {
        if (encoded == null) {
            return null;
        }
        try {
            synchronized (DECODER) {
                return DECODER.decodeBuffer(encoded);
            }
        } catch (IOException e) {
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
