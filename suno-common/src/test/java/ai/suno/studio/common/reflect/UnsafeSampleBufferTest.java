package ai.suno.studio.common.reflect;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class UnsafeSampleBufferTest {

    @Test
    public void storesAndReadsSamples() {
        UnsafeSampleBuffer buffer = new UnsafeSampleBuffer(128);
        try {
            buffer.put(0, (short) 1234);
            buffer.put(127, (short) -4321);
            assertEquals(1234, buffer.get(0));
            assertEquals(-4321, buffer.get(127));
            assertEquals(0, buffer.get(64));
        } finally {
            buffer.free();
        }
    }

    @Test
    public void mixInClipsAtFullScale() {
        UnsafeSampleBuffer left = new UnsafeSampleBuffer(4);
        UnsafeSampleBuffer right = new UnsafeSampleBuffer(4);
        try {
            for (int i = 0; i < 4; i++) {
                left.put(i, (short) 30000);
                right.put(i, (short) 30000);
            }
            left.mixIn(right, 1.0d);
            assertEquals(Short.MAX_VALUE, left.get(0));
        } finally {
            left.free();
            right.free();
        }
    }

    @Test(expected = IllegalStateException.class)
    public void useAfterFreeIsRejected() {
        UnsafeSampleBuffer buffer = new UnsafeSampleBuffer(8);
        buffer.free();
        buffer.get(0);
    }

    @Test
    public void copiesBackToHeap() {
        UnsafeSampleBuffer buffer = new UnsafeSampleBuffer(3);
        try {
            buffer.put(1, (short) 7);
            short[] copy = buffer.toArray();
            assertEquals(3, copy.length);
            assertEquals(7, copy[1]);
        } finally {
            buffer.free();
        }
    }
}
