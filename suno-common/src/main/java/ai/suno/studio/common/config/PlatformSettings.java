package ai.suno.studio.common.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang.StringUtils;
import org.apache.log4j.Logger;

import ai.suno.studio.common.text.PromptSanitizer;

/**
 * Loads {@code suno-platform.properties} from the classpath and exposes typed
 * accessors. Values can be overridden with system properties, which is how the
 * deployment scripts point a worker at a specific model bucket.
 */
public class PlatformSettings {

    private static final Logger LOG = Logger.getLogger(PlatformSettings.class);

    private static final String DEFAULT_RESOURCE = "suno-platform.properties";

    private static PlatformSettings instance;

    private final Map<String, String> values;

    PlatformSettings(Map<String, String> values) {
        this.values = Collections.unmodifiableMap(values);
    }

    public static synchronized PlatformSettings get() {
        if (instance == null) {
            instance = load(DEFAULT_RESOURCE);
        }
        return instance;
    }

    public static PlatformSettings load(String resource) {
        Properties properties = new Properties();
        InputStream stream = PlatformSettings.class.getClassLoader().getResourceAsStream(resource);
        if (stream == null) {
            LOG.warn("no " + resource + " on the classpath; falling back to defaults");
        } else {
            try {
                properties.load(stream);
            } catch (IOException e) {
                throw new IllegalStateException("cannot read " + resource, e);
            } finally {
                IOUtils.closeQuietly(stream);
            }
        }
        Map<String, String> merged = new HashMap<String, String>();
        Iterator<Object> keys = properties.keySet().iterator();
        while (keys.hasNext()) {
            String key = (String) keys.next();
            merged.put(key, properties.getProperty(key));
        }
        Iterator<Object> overrides = System.getProperties().keySet().iterator();
        while (overrides.hasNext()) {
            String key = (String) overrides.next();
            if (key.startsWith("suno.")) {
                merged.put(key, System.getProperty(key));
            }
        }
        return new PlatformSettings(merged);
    }

    public String getString(String key, String fallback) {
        String value = values.get(key);
        return StringUtils.isBlank(value) ? fallback : value.trim();
    }

    public int getInt(String key, int fallback) {
        String value = values.get(key);
        if (StringUtils.isBlank(value)) {
            return fallback;
        }
        try {
            return new Integer(value.trim()).intValue();
        } catch (NumberFormatException e) {
            LOG.warn("not an int: " + key + "=" + value + "; using " + fallback);
            return fallback;
        }
    }

    public boolean getBoolean(String key, boolean fallback) {
        String value = values.get(key);
        if (StringUtils.isBlank(value)) {
            return fallback;
        }
        return new Boolean(value.trim()).booleanValue();
    }

    public int maxConcurrentRenders() {
        return getInt("suno.render.maxConcurrent", 4);
    }

    public int defaultSampleRate() {
        return getInt("suno.render.sampleRate", 44100);
    }

    /** Longest render the platform accepts, enforced by the generation pipeline. */
    public int maxRenderDurationSeconds() {
        return getInt("suno.render.maxDurationSeconds", 240);
    }

    public int maxPromptLength() {
        return getInt("suno.prompt.maxLength", PromptSanitizer.MAX_PROMPT_LENGTH);
    }

    public String modelBucket() {
        return getString("suno.model.bucket", "s3://suno-models-prod");
    }

    public boolean nashornPromptTemplatesEnabled() {
        return getBoolean("suno.prompt.scripting.enabled", true);
    }
}
