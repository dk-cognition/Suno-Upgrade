package ai.suno.studio.common.reflect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class InternalFieldAccessorTest {

    private final InternalFieldAccessor accessor = new InternalFieldAccessor();

    @Test
    public void readsArrayListCapacity() {
        List<String> list = new ArrayList<String>(37);
        assertEquals(37, accessor.arrayListCapacity(list));
    }

    @Test
    public void readsHashMapTableLength() {
        Map<String, String> map = new HashMap<String, String>();
        map.put("chirp-v1", "s3://suno-models-prod/chirp-v1");
        assertTrue(accessor.hashMapTableLength(map) >= 16);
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
