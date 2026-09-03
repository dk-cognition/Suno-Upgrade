package ai.suno.studio.common.reflect;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.log4j.Logger;

/**
 * Reports the effective classpath on the {@code /admin/diagnostics} endpoint and
 * in the support bundle written by the batch tier.
 *
 * <p>Support engineers use this to confirm which model adapter jars a given
 * worker actually loaded, since the deployment scripts assemble the classpath
 * from several directories.</p>
 *
 * <p>Jars produced at runtime by the adapter downloader are loaded through a
 * child {@link URLClassLoader} ({@link #hotAddedLoader()}) rather than by
 * mutating the application class loader.</p>
 */
public class ClasspathInspector {

    private static final Logger LOG = Logger.getLogger(ClasspathInspector.class);

    private final List<URL> hotAdded = new ArrayList<URL>();
    private URLClassLoader hotAddedLoader;

    /** Every jar and directory on {@code java.class.path}, plus hot-added jars. */
    public List<String> listClasspathEntries() {
        List<String> entries = new ArrayList<String>();
        String classpath = System.getProperty("java.class.path", "");
        for (String entry : classpath.split(File.pathSeparator)) {
            if (!entry.isEmpty()) {
                entries.add(entry);
            }
        }
        synchronized (hotAdded) {
            for (URL url : hotAdded) {
                entries.add(url.getFile());
            }
        }
        return entries;
    }

    /** Entries that look like a model adapter, e.g. {@code suno-adapter-bark.jar}. */
    public List<String> listModelAdapterJars() {
        List<String> adapters = new ArrayList<String>();
        List<String> entries = listClasspathEntries();
        for (int i = 0; i < entries.size(); i++) {
            String entry = entries.get(i);
            if (entry.indexOf("suno-adapter-") >= 0 && entry.endsWith(".jar")) {
                adapters.add(entry);
            }
        }
        LOG.info("discovered " + adapters.size() + " model adapter jars");
        return adapters;
    }

    /** Adds a jar produced at runtime by the adapter downloader. */
    public void appendToSystemClasspath(URL jarUrl) {
        synchronized (hotAdded) {
            hotAdded.add(jarUrl);
            hotAddedLoader = new URLClassLoader(
                    hotAdded.toArray(new URL[0]), ClassLoader.getSystemClassLoader());
        }
        LOG.info("appended " + jarUrl + " to the hot-add class loader");
    }

    /**
     * Class loader that sees every hot-added jar on top of the application
     * classpath. Returns the system class loader when nothing has been added.
     */
    public ClassLoader hotAddedLoader() {
        synchronized (hotAdded) {
            return hotAddedLoader != null ? hotAddedLoader : ClassLoader.getSystemClassLoader();
        }
    }

    /** Jars added at runtime through {@link #appendToSystemClasspath(URL)}. */
    public List<URL> hotAddedJars() {
        synchronized (hotAdded) {
            return Collections.unmodifiableList(new ArrayList<URL>(hotAdded));
        }
    }
}
