package com.eventforge.persistence;

import org.bukkit.plugin.java.JavaPlugin;
import com.eventforge.util.EventForgeLogger;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.logging.Level;

/**
 * Dedicated bounded executor for all database operations.
 * <p>
 * Ensures no blocking SQL occurs on the server thread. Uses a fixed
 * thread pool with a bounded queue to prevent unbounded memory growth.
 * All SQL operations are submitted here and executed asynchronously.
 */
public class DatabaseExecutor implements AutoCloseable {

    private static final int POOL_SIZE = 1;
    private static final int QUEUE_CAPACITY = 1000;

    /**
     * Rejection policy: {@link ThreadPoolExecutor.AbortPolicy}.
     * CallerRunsPolicy was rejected because it can execute rejected tasks
     * directly on the submitting (server) thread, violating the no-blocking-SQL
     * requirement. AbortPolicy rejects the task and submit() returns a
     * CompletableFuture that completes exceptionally.
     */

    private final EventForgeLogger logger;
    private final DatabaseManager databaseManager;
    private final ThreadPoolExecutor executor;
    private final AtomicBoolean shutdown = new AtomicBoolean(false);
    private final CopyOnWriteArrayList<CompletableFuture<?>> pendingFutures = new CopyOnWriteArrayList<>();

    public DatabaseExecutor(JavaPlugin plugin, EventForgeLogger logger,
                            DatabaseManager databaseManager) {
        this.logger = logger;
        this.databaseManager = databaseManager;

        BlockingQueue<Runnable> workQueue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
        this.executor = new ThreadPoolExecutor(
                POOL_SIZE, POOL_SIZE,
                0L, TimeUnit.MILLISECONDS,
                workQueue,
                r -> new Thread(r, "eventforge-db-" + r.hashCode()),
                new ThreadPoolExecutor.AbortPolicy()
        );

        if (logger != null) {
            logger.info("Database executor initialized (pool=" + POOL_SIZE + ", queue=" + QUEUE_CAPACITY + ")");
        }
    }

    /**
     * Submits a database operation for asynchronous execution.
     *
     * @param operation the operation to execute
     * @param <T>       the result type
     * @return a future representing the pending result
     * @throws RejectedExecutionException if the queue is full
     */
    public <T> CompletableFuture<T> submit(DatabaseOperation<T> operation) {
        if (shutdown.get()) {
            CompletableFuture<T> future = new CompletableFuture<>();
            future.completeExceptionally(
                    new RejectedExecutionException("Database executor is shut down"));
            return future;
        }

        CompletableFuture<T> future = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                Connection conn = null;
                try {
                    conn = DriverManager.getConnection(databaseManager.getJdbcUrl());
                    conn.setAutoCommit(true);
                    // Set busy timeout for SQLite writer contention (5 seconds)
                    try (Statement stmt = conn.createStatement()) {
                        stmt.execute("PRAGMA busy_timeout = 5000");
                    }
                    T result = operation.execute(conn);
                    future.complete(result);
                } catch (Exception ex) {
                    if (logger != null) {
                        logger.log(Level.SEVERE, "Database operation failed", ex);
                    }
                    future.completeExceptionally(ex);
                } finally {
                    if (conn != null) {
                        try {
                            conn.close();
                        } catch (SQLException ignored) {
                        }
                    }
                }
            });
        } catch (RejectedExecutionException ex) {
            // Queue is full: never execute on the submitting thread
            future.completeExceptionally(ex);
        }
        pendingFutures.add(future);
        return future;
    }

    /**
     * Submits a database operation that returns no result.
     */
    public CompletableFuture<Void> execute(DatabaseOperation<Void> operation) {
        return submit(operation);
    }

    /**
     * Functional interface for database operations.
     */
    @FunctionalInterface
    public interface DatabaseOperation<T> {
        T execute(Connection connection) throws SQLException;
    }

    /**
     * Shuts down the executor, waiting for queued tasks to complete.
     */
    @Override
    public void close() {
        if (shutdown.compareAndSet(false, true)) {
            // Complete all pending futures exceptionally before shutting down
            // so callers never block forever on get()
            for (CompletableFuture<?> future : pendingFutures) {
                if (!future.isDone()) {
                    future.completeExceptionally(
                            new RejectedExecutionException("Database executor is shut down"));
                }
            }
            pendingFutures.clear();

            executor.shutdown();
            try {
                if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException ex) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
            if (logger != null) {
                logger.info("Database executor shut down");
            }
        }
    }
}