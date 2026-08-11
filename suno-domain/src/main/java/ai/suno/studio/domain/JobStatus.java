package ai.suno.studio.domain;

/**
 * Lifecycle of a generation job.
 *
 * <pre>
 *   QUEUED -> RENDERING -> MASTERING -> COMPLETED
 *                       \-> FAILED
 *   QUEUED -> CANCELLED
 * </pre>
 */
public enum JobStatus {

    QUEUED,
    RENDERING,
    MASTERING,
    COMPLETED,
    FAILED,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }

    public boolean canTransitionTo(JobStatus next) {
        switch (this) {
            case QUEUED:
                return next == RENDERING || next == CANCELLED || next == FAILED;
            case RENDERING:
                return next == MASTERING || next == FAILED || next == CANCELLED;
            case MASTERING:
                return next == COMPLETED || next == FAILED;
            default:
                return false;
        }
    }
}
