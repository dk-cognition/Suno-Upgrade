package ai.suno.studio.common.reflect;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

import org.apache.log4j.Logger;

/**
 * Reports the effective classpath on the {@code /admin/diagnostics} endpoint and
 * in the support bundle written by the batch tier.
 *
 * <p>Support engineers use this to confirm which model adapter jars a given
 * worker actually loaded, since the deployment scripts assemble the classpath
 * from several directories.</p>
 */
public class ClasspathInspector {

    private static final Logger LOG = Logger.getLogger(ClasspathInspector.class);

    /** Every jar and directory visible to the system class loader. */
    public List<String> listClasspathEntries() {
        List<String> entries = new ArrayList<String>();
        URLClassLoader systemLoader = (URLClassLoader) ClassLoader.getSystemClassLoader();
        URL[] urls = systemLoader.getURLs();
        for (int i = 0; i < urls.length; i++) {
            entries.add(urls[i].getFile());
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
        try {
            URLClassLoader systemLoader = (URLClassLoader) ClassLoader.getSystemClassLoader();
            java.lang.reflect.Method addUrl =
                    URLClassLoader.class.getDeclaredMethod("addURL", URL.class);
            addUrl.setAccessible(true);
            addUrl.invoke(systemLoader, jarUrl);
            LOG.info("appended " + jarUrl + " to the system classpath");
        } catch (Exception e) {
            throw new IllegalStateException("cannot extend the system classpath with " + jarUrl, e);
        }
    }
}
