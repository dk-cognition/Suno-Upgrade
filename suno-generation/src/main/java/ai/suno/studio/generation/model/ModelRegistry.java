package ai.suno.studio.generation.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;

/**
 * Resolves a checkpoint name to a {@link ModelAdapter} instance.
 *
 * <p>The built-in adapters are registered eagerly. Additional adapters are
 * declared in {@code suno.model.adapters} as a comma separated list of class
 * names and instantiated reflectively, which lets ops roll out a new checkpoint
 * by dropping a jar on the worker classpath.</p>
 */
public class ModelRegistry {

    private static final Logger LOG = Logger.getLogger(ModelRegistry.class);

    private static final Class<?>[] BUILT_IN = {
            ChirpV2Adapter.class, RetroSynthAdapter.class, LoFiAdapter.class
    };

    private final Map<String, ModelAdapter> adapters = new HashMap<String, ModelAdapter>();

    public ModelRegistry() {
        for (int i = 0; i < BUILT_IN.length; i++) {
            register(instantiate(BUILT_IN[i]));
        }
    }

    /** Registers the adapters named in the given comma separated property. */
    public void registerFromProperty(String classNames) {
        if (classNames == null || classNames.trim().length() == 0) {
            return;
        }
        String[] names = classNames.split(",");
        for (int i = 0; i < names.length; i++) {
            String className = names[i].trim();
            if (className.length() == 0) {
                continue;
            }
            try {
                Class<?> type = Class.forName(className);
                register(instantiate(type));
            } catch (ClassNotFoundException e) {
                LOG.error("model adapter not on the classpath: " + className, e);
            }
        }
    }

    public void register(ModelAdapter adapter) {
        adapters.put(adapter.checkpointName(), adapter);
        LOG.info("registered model adapter " + adapter.checkpointName()
                + " at " + adapter.nativeSampleRate() + " Hz");
    }

    public ModelAdapter require(String checkpointName) {
        ModelAdapter adapter = adapters.get(checkpointName);
        if (adapter == null) {
            throw new IllegalArgumentException("unknown model checkpoint: " + checkpointName);
        }
        return adapter;
    }

    /** Falls back to {@code chirp-v2} when the requested checkpoint is missing. */
    public ModelAdapter resolveOrDefault(String checkpointName) {
        ModelAdapter adapter = adapters.get(checkpointName);
        if (adapter == null) {
            LOG.warn("checkpoint " + checkpointName + " is not loaded; falling back to chirp-v2");
            return require("chirp-v2");
        }
        return adapter;
    }

    public List<String> checkpointNames() {
        List<String> names = new ArrayList<String>(adapters.keySet());
        Collections.sort(names);
        return names;
    }

    public int size() {
        return adapters.size();
    }

    /** Checkpoints that can render at or above the requested sample rate. */
    public List<String> checkpointsAtLeast(int sampleRate) {
        List<String> matching = new ArrayList<String>();
        Iterator<ModelAdapter> it = adapters.values().iterator();
        while (it.hasNext()) {
            ModelAdapter adapter = it.next();
            if (adapter.nativeSampleRate() >= sampleRate) {
                matching.add(adapter.checkpointName());
            }
        }
        Collections.sort(matching);
        return matching;
    }

    private ModelAdapter instantiate(Class<?> type) {
        try {
            Object instance = type.newInstance();
            if (!(instance instanceof ModelAdapter)) {
                throw new IllegalArgumentException(type.getName() + " is not a ModelAdapter");
            }
            return (ModelAdapter) instance;
        } catch (InstantiationException e) {
            throw new IllegalStateException("cannot instantiate " + type.getName(), e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("no public no-arg constructor on " + type.getName(), e);
        }
    }
}
