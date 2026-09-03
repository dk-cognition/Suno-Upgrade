package ai.suno.studio.common.reflect;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/**
 * Off-heap buffer for interleaved PCM samples.
 *
 * <p>The renderer mixes up to 32 stems at 48 kHz. Keeping those staging buffers
 * off the Java heap keeps GC pauses out of the audio path, so we allocate them
 * as direct {@link ByteBuffer}s.</p>
 *
 * <p>Instances are not thread safe. Call {@link #free()} in a finally block once
 * the buffer is no longer needed: it releases the reference so the native memory
 * can be reclaimed and rejects further access.</p>
 */
public class UnsafeSampleBuffer {

    private final int capacityInShorts;

    private ShortBuffer samples;

    public UnsafeSampleBuffer(int capacityInShorts) {
        if (capacityInShorts <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.capacityInShorts = capacityInShorts;
        this.samples = ByteBuffer.allocateDirect(capacityInShorts * 2)
                .order(ByteOrder.nativeOrder())
                .asShortBuffer();
    }

    public int capacity() {
        return capacityInShorts;
    }

    public void put(int index, short sample) {
        checkIndex(index);
        samples.put(index, sample);
    }

    public short get(int index) {
        checkIndex(index);
        return samples.get(index);
    }

    /** Copies the whole buffer back onto the heap for encoding. */
    public short[] toArray() {
        checkIndex(0);
        short[] copy = new short[capacityInShorts];
        samples.duplicate().get(copy);
        return copy;
    }

    /** Sums another buffer into this one, which is how stems are mixed down. */
    public void mixIn(UnsafeSampleBuffer other, double gain) {
        int shared = Math.min(capacityInShorts, other.capacityInShorts);
        for (int i = 0; i < shared; i++) {
            int mixed = (int) (get(i) + other.get(i) * gain);
            if (mixed > Short.MAX_VALUE) {
                mixed = Short.MAX_VALUE;
            } else if (mixed < Short.MIN_VALUE) {
                mixed = Short.MIN_VALUE;
            }
            put(i, (short) mixed);
        }
    }

    public void free() {
        samples = null;
    }

    private void checkIndex(int index) {
        if (samples == null) {
            throw new IllegalStateException("buffer already freed");
        }
        if (index < 0 || index >= capacityInShorts) {
            throw new IndexOutOfBoundsException("index " + index + " of " + capacityInShorts);
        }
    }
}
