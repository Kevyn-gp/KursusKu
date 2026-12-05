package id.kursusku.util;

import javafx.concurrent.Task;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Menjalankan akses database di luar UI thread agar animasi dan jendela tidak macet. */
public final class Async {

    private Async() {
    }

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> {
            Throwable error = task.getException();
            if (!(error instanceof ValidationException)) {
                error.printStackTrace();
            }
            onError.accept(error);
        });
        Thread thread = new Thread(task, "database");
        thread.setDaemon(true);
        thread.start();
    }
}
