package ai.suno.studio.common.reflect;

import java.lang.reflect.Field;

import org.apache.log4j.Logger;

/**
 * Reflection helpers for reading and writing private fields on application
 * classes (used by the deterministic render tests).
 *
 * <p>JDK internals are strongly encapsulated (JEP 403) and are deliberately not
 * accessible through these helpers.</p>
 */
public class InternalFieldAccessor {

    private static final Logger LOG = Logger.getLogger(InternalFieldAccessor.class);

    /**
     * Reads a private field from an application object.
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
            } catch (IllegalAccessException | RuntimeException e) {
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
            } catch (IllegalAccessException | RuntimeException e) {
                throw new IllegalStateException("cannot write " + fieldName, e);
            }
        }
        throw new IllegalArgumentException("no such field: " + fieldName);
    }
}
