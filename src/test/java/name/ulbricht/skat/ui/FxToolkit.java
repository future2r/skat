package name.ulbricht.skat.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

/**
 * Runs test code on the JavaFX thread; starts the toolkit when it is needed first. No window opens.
 */
final class FxToolkit {

    private static boolean started;

    private FxToolkit() {
    }

    /** Test code without a result. */
    interface Action {

        void run() throws Exception;
    }

    /** Runs {@code action} on the JavaFX thread and waits for its end; its exceptions are passed on. */
    static void run(final Action action) throws Exception {
        call(() -> {
            action.run();
            return null;
        });
    }

    /** Runs {@code code} on the JavaFX thread and waits for its result; its exceptions are passed on. */
    static synchronized <T> T call(final Callable<T> code) throws Exception {
        final var done = new CompletableFuture<T>();
        final Runnable task = () -> {
            try {
                done.complete(code.call());
            } catch (final Throwable t) {
                done.completeExceptionally(t);
            }
        };
        if (started) {
            Platform.runLater(task);
        } else {
            started = true;
            Platform.startup(task);
        }
        return done.get(60, TimeUnit.SECONDS);
    }
}
