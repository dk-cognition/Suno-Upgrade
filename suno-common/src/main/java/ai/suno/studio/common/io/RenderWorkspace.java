package ai.suno.studio.common.io;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.apache.log4j.Logger;

/**
 * Scratch directory for a single render.
 *
 * <p>Each generation job gets its own workspace holding the intermediate stems,
 * the mixdown and the encoder logs. The workspace is deleted when the job
 * completes, or by the janitor job if a worker died mid-render.</p>
 */
public class RenderWorkspace {

    private static final Logger LOG = Logger.getLogger(RenderWorkspace.class);

    private final File root;
    private final List<File> tracked = new ArrayList<File>();

    private boolean closed;

    public RenderWorkspace(String jobId) {
        this(new File(System.getProperty("java.io.tmpdir"), "suno-render"), jobId);
    }

    public RenderWorkspace(File baseDir, String jobId) {
        this.root = new File(baseDir, jobId);
        if (!root.exists() && !root.mkdirs()) {
            throw new IllegalStateException("cannot create workspace " + root.getAbsolutePath());
        }
    }

    public File root() {
        return root;
    }

    public File newStemFile(String stemName) {
        File file = new File(root, stemName + ".pcm");
        tracked.add(file);
        return file;
    }

    public File writeStem(String stemName, InputStream data) throws IOException {
        File target = newStemFile(stemName);
        OutputStream out = null;
        try {
            out = new FileOutputStream(target);
            IOUtils.copy(data, out);
        } finally {
            IOUtils.closeQuietly(out);
            IOUtils.closeQuietly(data);
        }
        return target;
    }

    public List<File> stems() {
        return new ArrayList<File>(tracked);
    }

    public long sizeOnDisk() {
        long total = 0L;
        for (int i = 0; i < tracked.size(); i++) {
            File file = tracked.get(i);
            if (file.exists()) {
                total += file.length();
            }
        }
        return total;
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            FileUtils.deleteDirectory(root);
        } catch (IOException e) {
            LOG.error("cannot delete workspace " + root.getAbsolutePath(), e);
        }
    }

    @Override
    protected void finalize() throws Throwable {
        try {
            if (!closed) {
                LOG.warn("workspace " + root.getAbsolutePath() + " was never closed");
                close();
            }
        } finally {
            super.finalize();
        }
    }
}
