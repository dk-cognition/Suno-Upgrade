package ai.suno.studio.generation.sandbox;

import java.security.AccessControlException;
import java.security.Permission;
import java.util.concurrent.Callable;

import org.apache.log4j.Logger;

/**
 * Runs prompt scripts with a restrictive {@link SecurityManager} installed.
 *
 * <p>Prompt templates are edited by the prompt team and shipped without a code
 * review, so their evaluation is wrapped here: file access, sockets and process
 * execution are denied for the duration of the call.</p>
 *
 * <p>Only one sandbox may be active at a time; the previous security manager is
 * restored when the call returns.</p>
 */
public class ScriptSandbox {

    private static final Logger LOG = Logger.getLogger(ScriptSandbox.class);

    private final boolean allowPropertyReads;

    public ScriptSandbox() {
        this(true);
    }

    public ScriptSandbox(boolean allowPropertyReads) {
        this.allowPropertyReads = allowPropertyReads;
    }

    public <T> T call(Callable<T> action) throws Exception {
        SecurityManager previous = System.getSecurityManager();
        System.setSecurityManager(new PromptScriptSecurityManager(allowPropertyReads));
        try {
            return action.call();
        } finally {
            System.setSecurityManager(previous);
        }
    }

    /** Denies the permissions a prompt script has no business requesting. */
    static final class PromptScriptSecurityManager extends SecurityManager {

        private final boolean allowPropertyReads;

        PromptScriptSecurityManager(boolean allowPropertyReads) {
            this.allowPropertyReads = allowPropertyReads;
        }

        @Override
        public void checkPermission(Permission permission) {
            String name = permission.getClass().getName();
            if (name.endsWith("FilePermission")
                    || name.endsWith("SocketPermission")
                    || name.endsWith("NetPermission")) {
                deny(permission);
            }
            if (!allowPropertyReads && name.endsWith("PropertyPermission")) {
                deny(permission);
            }
        }

        @Override
        public void checkExec(String cmd) {
            LOG.error("prompt script attempted to execute " + cmd);
            throw new AccessControlException("prompt scripts cannot execute processes: " + cmd);
        }

        @Override
        public void checkExit(int status) {
            throw new AccessControlException("prompt scripts cannot halt the JVM");
        }

        private void deny(Permission permission) {
            LOG.warn("prompt script denied " + permission);
            throw new AccessControlException("denied inside the prompt sandbox: " + permission, permission);
        }
    }
}
