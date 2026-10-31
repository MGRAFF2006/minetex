package dev.minetex.client;

/** Render-thread accounting for sign resources whose fonts are resolved after submission. */
public final class SignFrameState {
    private int frameDepth;
    private int worldDepth;
    private boolean outerFrameCompleted;
    private boolean poisoned;
    private boolean sessionOpen;
    private boolean retirementPending;
    private boolean shutdown;

    public void beginFrame() {
        if (frameDepth++ == 0) {
            outerFrameCompleted = false;
        }
    }

    /** Called after native submit/present/endFrame, never for an acquired-surface no-op. */
    public void completedFrame() {
        if (frameDepth == 1) {
            outerFrameCompleted = true;
        }
    }

    /** True only when a genuinely completed outer frame can retire queued sign resources. */
    public boolean endFrame() {
        if (frameDepth <= 0) {
            poisoned = true;
            return false;
        }
        return --frameDepth == 0 && outerFrameCompleted && worldDepth == 0 && !poisoned && !shutdown;
    }

    /** Both audited native world-render call sites use this guard, including panorama. */
    public void renderWorld(Runnable render) {
        worldDepth++;
        boolean completed = false;
        try {
            render.run();
            completed = true;
        } finally {
            worldDepth--;
            // Native failed submissions/prepared views may survive a caught panorama error.
            // Do not recover this latch on a later title frame, reload or world replacement.
            if (!completed) {
                poisoned = true;
            }
        }
    }

    public boolean isPoisoned() {
        return poisoned;
    }

    public void beginSession() {
        sessionOpen = true;
    }

    public void retireSession(boolean hasPendingEntries) {
        sessionOpen = false;
        retirementPending |= hasPendingEntries;
    }

    public void retirementDrained() {
        retirementPending = false;
    }

    public boolean mayAdmit() {
        return sessionOpen && !retirementPending && !poisoned && !shutdown;
    }

    /** Only the native shutdown hook, after both renderers close, may release poisoned entries. */
    public void shutdown() {
        shutdown = true;
        sessionOpen = false;
    }
}
