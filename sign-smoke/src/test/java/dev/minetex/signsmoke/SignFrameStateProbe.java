package dev.minetex.signsmoke;

import dev.minetex.client.SignFrameState;

/** Small offline checks of the production retirement contract; no game or substitute renderer. */
public final class SignFrameStateProbe {
    public static void main(String[] args) {
        SignFrameState normal = new SignFrameState();
        normal.beginFrame();
        normal.renderWorld(() -> {});
        normal.completedFrame();
        require(normal.endFrame(), "completed normal frame permits retirement");
        normal.beginFrame();
        require(!normal.endFrame(), "acquired-surface no-op is not a completed frame");

        SignFrameState nested = new SignFrameState();
        nested.beginFrame();
        nested.beginFrame();
        nested.completedFrame();
        require(!nested.endFrame(), "nested frame cannot release outer resources");
        require(!nested.endFrame(), "nested completion cannot mark an incomplete outer frame");
        nested.beginFrame();
        nested.completedFrame();
        nested.beginFrame();
        require(!nested.endFrame(), "nested no-op cannot retire resources");
        require(nested.endFrame(), "nested no-op does not erase actual outer completion");

        SignFrameState direct = new SignFrameState();
        direct.renderWorld(() -> {
            direct.beginFrame();
            direct.completedFrame();
            require(!direct.endFrame(), "forced frame during direct world render cannot drain");
        });
        direct.beginFrame();
        require(!direct.endFrame(), "no-op after direct render cannot drain");
        direct.beginFrame();
        direct.completedFrame();
        require(direct.endFrame(), "next completed frame can drain successful direct render");

        SignFrameState replacement = new SignFrameState();
        replacement.beginSession();
        require(replacement.mayAdmit(), "installed world admits sign formulas");
        replacement.retireSession(true);
        replacement.beginSession();
        require(!replacement.mayAdmit(), "new world cannot allocate beside pending retired resources");
        replacement.beginFrame();
        replacement.completedFrame();
        require(replacement.endFrame(), "completed frame permits the old session to drain");
        replacement.retirementDrained();
        require(replacement.mayAdmit(), "new session admits only after retirement really drains");

        SignFrameState failed = new SignFrameState();
        RuntimeException original = new IllegalStateException("injected native world failure");
        int[] calls = {0};
        try {
            failed.renderWorld(() -> { calls[0]++; throw original; });
            throw new AssertionError("native failure was swallowed");
        } catch (RuntimeException observed) {
            require(observed == original, "propagate identical original exception");
        }
        require(calls[0] == 1 && failed.isPoisoned(), "failed native render runs once and poisons admission");
        failed.retireSession(true);
        failed.beginSession();
        require(!failed.mayAdmit(), "world replacement cannot clear poison or admit new resources");
        failed.renderWorld(() -> calls[0]++);
        require(calls[0] == 2, "poison must not suppress native rendering");
        for (int i = 0; i < 3; i++) {
            failed.beginFrame();
            failed.completedFrame();
            require(!failed.endFrame(), "later completed title/world frames cannot clear poison");
        }
        failed.shutdown();
        failed.retirementDrained();
        failed.beginSession();
        require(failed.isPoisoned() && !failed.mayAdmit(), "shutdown drains resources without resetting poison/admission");
        replacement.shutdown();
        replacement.beginSession();
        require(!replacement.mayAdmit(), "normal renderer shutdown permanently stops admission");

        SignFrameState fatal = new SignFrameState();
        Error originalError = new AssertionError("injected native error");
        try {
            fatal.renderWorld(() -> { throw originalError; });
            throw new AssertionError("native error was swallowed");
        } catch (Error observed) {
            require(observed == originalError && fatal.isPoisoned(), "errors also retain original identity and poison");
        }

        SignFrameState abandoned = new SignFrameState();
        abandoned.beginFrame(); // Native exception prevents the RETURN hook.
        abandoned.beginFrame();
        abandoned.completedFrame();
        require(!abandoned.endFrame(), "an abandoned outer frame remains fail-closed");
        System.out.println("PASS sign retirement: normal/no-op/nested/direct/exception/identity/world-replacement/shutdown contracts");
    }

    private static void require(boolean condition, String reason) {
        if (!condition) { throw new AssertionError(reason); }
    }
}
