package ai.suno.studio.common.reflect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.ArrayList;

import org.junit.Test;

public class InternalFieldAccessorTest {

    private final InternalFieldAccessor accessor = new InternalFieldAccessor();

    @Test
    public void readsPrivateFieldOnOwnType() {
        Holder holder = new Holder();
        assertEquals(1L, accessor.readField(holder, "seed"));
    }

    @Test
    public void unknownFieldReturnsNull() {
        assertNull(accessor.readField(new ArrayList<String>(), "notAField"));
    }

    @Test
    public void writesPrivateFieldOnOwnType() {
        Holder holder = new Holder();
        accessor.writeField(holder, "seed", Long.valueOf(99L));
        assertEquals(99L, holder.seed);
    }

    private static class Holder {
        private long seed = 1L;
    }
}
