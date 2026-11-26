package com.pipita.inventory.support;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/** Coordinates starts; it deliberately makes no guarantee about database-query overlap. */
public final class ConcurrentTestTasks {
    private ConcurrentTestTasks() { }

    public record Outcome<T>(T value, Exception failure) {
        public T requireSuccess() {
            if (failure != null) throw new AssertionError("Worker failed", failure);
            return value;
        }
    }

    public static <T> List<Outcome<T>> run(int count, Callable<T> task, Runnable retainTestData) {
        try (Workers workers = new Workers(count, retainTestData)) {
            CountDownLatch ready = new CountDownLatch(count);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Outcome<T>>> futures = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                futures.add(workers.pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new AssertionError("Coordinator did not release workers");
                    }
                    try {
                        return new Outcome<>(task.call(), null);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw exception;
                    } catch (Exception exception) {
                        return new Outcome<T>(null, exception);
                    }
                }));
            }
            if (!ready.await(10, TimeUnit.SECONDS)) throw new AssertionError("Workers were not ready");
            start.countDown();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            List<Outcome<T>> outcomes = new ArrayList<>();
            for (Future<Outcome<T>> future : futures) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) throw new TimeoutException("Workers exceeded the shared deadline");
                outcomes.add(future.get(remaining, TimeUnit.NANOSECONDS));
            }
            return outcomes;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for workers", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new AssertionError("Concurrent task did not complete successfully", exception);
        }
    }

    private static final class Workers implements AutoCloseable {
        private final ExecutorService pool;
        private final Runnable retainTestData;

        private Workers(int count, Runnable retainTestData) {
            pool = Executors.newFixedThreadPool(count);
            this.retainTestData = retainTestData;
        }

        @Override
        public void close() {
            pool.shutdownNow();
            // Wait even when the caller was interrupted; restore its status afterward.
            boolean interrupted = Thread.interrupted();
            boolean terminated = false;
            try {
                terminated = pool.awaitTermination(10, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                interrupted = true;
                throw new AssertionError("Interrupted while stopping workers", exception);
            } finally {
                if (!terminated) retainTestData.run();
                if (interrupted) Thread.currentThread().interrupt();
            }
            if (!terminated) throw new AssertionError("Workers did not stop; test data retained");
        }
    }
}
