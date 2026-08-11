package ai.suno.studio.common.reflect;

import java.lang.reflect.Field;

import org.apache.log4j.Logger;

import sun.misc.Unsafe;

/**
 * Off-heap buffer for interleaved PCM samples.
 *
 * <p>The renderer mixes up to 32 stems at 48 kHz. Keeping those staging buffers
 * off the Java heap keeps GC pauses out of the audio path, so we allocate them
 * through {@link Unsafe} and release them explicitly.</p>
 *
 * <p>Instances are not thread safe. Always call {@link #free()} in a finally
 * block; the finalizer is only a safety net for buffers leaked by legacy call
 * sites.</p>
 */
public class UnsafeSampleBuffer {

    private static final Logger LOG = Logger.getLogger(UnsafeSampleBuffer.class);

    private static final Unsafe UNSAFE = resolveUnsafe();

    private final int capacityInShorts;

    private long address;

    public UnsafeSampleBuffer(int capacityInShorts) {
        if (capacityInShorts <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        this.capacityInShorts = capacityInShorts;
        this.address = UNSAFE.allocateMemory(capacityInShorts * 2L);
        UNSAFE.setMemory(this.address, capacityInShorts * 2L, (byte) 0);
    }

    private static Unsafe resolveUnsafe() {
        try {
            Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            return (Unsafe) theUnsafe.get(null);
        } catch (Exception e) {
            throw new IllegalStateException("sun.misc.Unsafe is not available", e);
        }
    }

    public int capacity() {
        return capacityInShorts;
    }

    public void put(int index, short sample) {
        checkIndex(index);
        UNSAFE.putShort(address + (index * 2L), sample);
    }

    public short get(int index) {
        checkIndex(index);
        return UNSAFE.getShort(address + (index * 2L));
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
        if (address != 0L) {
            UNSAFE.freeMemory(address);
            address = 0L;
        }
    }

    private void checkIndex(int index) {
        if (address == 0L) {
            throw new IllegalStateException("buffer already freed");
        }
        if (index < 0 || index >= capacityInShorts) {
            throw new IndexOutOfBoundsException("index " + index + " of " + capacityInShorts);
        }
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            if (address != 0L) {
                LOG.warn("leaked sample buffer of " + capacityInShorts + " shorts; freeing in finalizer");
                free();
            }
        } finally {
            super.finalize();
        }
    }
}
