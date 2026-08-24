package ai.suno.studio.common.reflect;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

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

    private AdapterClassLoader adapterClassLoader;
    private final List<URL> adapterUrls = new ArrayList<URL>();

    /** Every jar and directory visible to the system class loader. */
    public List<String> listClasspathEntries() {
        List<String> entries = new ArrayList<String>();
        String classpath = System.getProperty("java.class.path");
        if (classpath == null) {
            return entries;
        }
        String[] paths = classpath.split(Pattern.quote(File.pathSeparator));
        for (int i = 0; i < paths.length; i++) {
            if (paths[i].length() > 0) {
                entries.add(paths[i]);
            }
        }
        return entries;
    }

    /** Entries that look like a model adapter, e.g. {@code suno-adapter-bark.jar}. */
    public List<String> listModelAdapterJars() {
        List<String> adapters = new ArrayList<String>();
        List<String> entries = listClasspathEntries();
        for (int i = 0; i < adapterUrls.size(); i++) {
            String entry = adapterUrls.get(i).getFile();
            if (entry.length() > 0) {
                entries.add(entry);
            }
        }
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
    public ClassLoader addAdapterJar(URL jarUrl) {
        if (adapterClassLoader == null) {
            adapterClassLoader = new AdapterClassLoader(getClass().getClassLoader());
        }
        adapterClassLoader.addURL(jarUrl);
        adapterUrls.add(jarUrl);
        LOG.info("added " + jarUrl + " to the adapter classpath");
        return adapterClassLoader;
    }

    public ClassLoader adapterClassLoader() {
        if (adapterClassLoader == null) {
            adapterClassLoader = new AdapterClassLoader(getClass().getClassLoader());
        }
        return adapterClassLoader;
    }

    private static class AdapterClassLoader extends URLClassLoader {

        AdapterClassLoader(ClassLoader parent) {
            super(new URL[0], parent);
        }

        public void addURL(URL url) {
            super.addURL(url);
        }
    }
}
