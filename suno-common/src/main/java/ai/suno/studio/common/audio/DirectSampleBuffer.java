package ai.suno.studio.common.audio;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/**
 * Off-heap buffer for interleaved PCM samples.
 *
 * <p>The renderer mixes up to 32 stems at 48 kHz. Keeping those staging buffers
 * off the Java heap keeps GC pauses out of the audio path.</p>
 *
 * <p>Instances are not thread safe. Always call {@link #free()} in a finally
 * block; the direct buffer is reclaimed by the garbage collector.</p>
 */
public class DirectSampleBuffer {

    private final int capacityInShorts;

    private ShortBuffer buffer;

    public DirectSampleBuffer(int capacityInShorts) {
        if (capacityInShorts <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.capacityInShorts = capacityInShorts;
        this.buffer = ByteBuffer.allocateDirect(Math.multiplyExact(capacityInShorts, 2))
                .order(ByteOrder.nativeOrder()).asShortBuffer();
    }

    public int capacity() {
        return capacityInShorts;
    }

    public void put(int index, short sample) {
        checkIndex(index);
        buffer.put(index, sample);
    }

    public short get(int index) {
        checkIndex(index);
        return buffer.get(index);
    }

    /** Copies the whole buffer back onto the heap for encoding. */
    public short[] toArray() {
        short[] copy = new short[capacityInShorts];
        for (int i = 0; i < capacityInShorts; i++) {
            copy[i] = get(i);
        }
        return copy;
    }

    /** Sums another buffer into this one, which is how stems are mixed down. */
    public void mixIn(DirectSampleBuffer other, double gain) {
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
        buffer = null;
    }

    private void checkIndex(int index) {
        if (buffer == null) {
            throw new IllegalStateException("buffer already freed");
        }
        if (index < 0 || index >= capacityInShorts) {
            throw new IndexOutOfBoundsException("index " + index + " of " + capacityInShorts);
        }
    }
}
