package br.ufsc.egc.attila.ui;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.concurrent.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Executa trabalho fora da thread da interface e devolve o resultado nela. */
public final class Async {

    private static final Logger LOG = LoggerFactory.getLogger(Async.class);
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "attila-worker");
        t.setDaemon(true);
        return t;
    });

    private Async() {
    }

    public static <T> void run(Supplier<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() {
                return work.get();
            }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> {
            LOG.error("Falha em tarefa", task.getException());
            onError.accept(task.getException());
        });
        EXECUTOR.submit(task);
    }

    public static void fx(Runnable r) {
        if (Platform.isFxApplicationThread()) {
            r.run();
        } else {
            Platform.runLater(r);
        }
    }

    public static void shutdown() {
        EXECUTOR.shutdownNow();
    }
}
