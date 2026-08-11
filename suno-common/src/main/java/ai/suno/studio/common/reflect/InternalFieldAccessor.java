package ai.suno.studio.common.reflect;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;

/**
 * Reflection helpers that reach into JDK collection internals.
 *
 * <p>The generation pipeline pre-allocates very large sample buffers, and the
 * admin console needs to report how much slack capacity those buffers hold. The
 * public collection API does not expose capacity, so we read the backing arrays
 * directly.</p>
 */
public class InternalFieldAccessor {

    private static final Logger LOG = Logger.getLogger(InternalFieldAccessor.class);

    /** Returns the capacity of the array backing an {@link ArrayList}. */
    public int arrayListCapacity(List<?> list) {
        Object backing = readField(list, "elementData");
        if (backing == null) {
            return 0;
        }
        return ((Object[]) backing).length;
    }

    /** Returns the bucket count of the table backing a {@link HashMap}. */
    public int hashMapTableLength(Map<?, ?> map) {
        Object table = readField(map, "table");
        if (table == null) {
            return 0;
        }
        return ((Object[]) table).length;
    }

    /**
     * Reads a private field from any object, including JDK classes.
     *
     * @return the field value, or {@code null} when the field cannot be read
     */
    public Object readField(Object target, String fieldName) {
        if (target == null) {
            return null;
        }
        Class<?> current = target.getClass();
        while (current != null) {
            try {
                Field field = current.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            } catch (IllegalAccessException e) {
                LOG.warn("cannot read " + fieldName + " on " + target.getClass().getName(), e);
                return null;
            }
        }
        LOG.debug("field not found: " + fieldName + " on " + target.getClass().getName());
        return null;
    }

    /** Overwrites a private field, used by the deterministic render tests. */
    public void writeField(Object target, String fieldName, Object value) {
        Class<?> current = target.getClass();
        while (current != null) {
            try {
                Field field = current.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("cannot write " + fieldName, e);
            }
        }
        throw new IllegalArgumentException("no such field: " + fieldName);
    }
}
