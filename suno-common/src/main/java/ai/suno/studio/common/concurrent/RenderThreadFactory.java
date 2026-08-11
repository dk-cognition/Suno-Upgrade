package ai.suno.studio.common.concurrent;

import java.lang.Thread.UncaughtExceptionHandler;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

import org.apache.log4j.Logger;

/**
 * Names and prioritises the threads that run audio renders so they are easy to
 * pick out in a thread dump.
 */
public class RenderThreadFactory implements ThreadFactory {

    private static final Logger LOG = Logger.getLogger(RenderThreadFactory.class);

    private final String prefix;
    private final boolean daemon;
    private final AtomicInteger counter = new AtomicInteger(0);

    public RenderThreadFactory(String prefix) {
        this(prefix, false);
    }

    public RenderThreadFactory(String prefix, boolean daemon) {
        this.prefix = prefix;
        this.daemon = daemon;
    }

    public Thread newThread(final Runnable runnable) {
        Thread thread = new Thread(new Runnable() {
            public void run() {
                LOG.debug("render thread starting");
                runnable.run();
            }
        });
        thread.setName(prefix + "-" + counter.incrementAndGet());
        thread.setDaemon(daemon);
        thread.setPriority(Thread.NORM_PRIORITY + 1);
        thread.setUncaughtExceptionHandler(new UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                LOG.error("render thread " + t.getName() + " died", e);
            }
        });
        return thread;
    }
}
