import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

// Main class — benchmarks WITH vs WITHOUT object pooling for 10,000 API requests.
public class ApiSimulation {

    // Configuration
    private static final int TOTAL_REQUESTS   = 10_000;
    private static final int POOL_SIZE        = 50;
    private static final int THREAD_POOL_SIZE = 100;
    private static final int VERBOSE_LIMIT    = 30;

    private static final DateTimeFormatter TIMESTAMP_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    public static void main(String[] args) {

        printBanner();

        System.out.printf("  Configuration:%n");
        System.out.printf("    Total Requests   : %,d%n", TOTAL_REQUESTS);
        System.out.printf("    Object Pool Size : %d%n", POOL_SIZE);
        System.out.printf("    Thread Pool Size : %d%n", THREAD_POOL_SIZE);
        System.out.println();

        long withPoolTime = runWithPooling();
        long withoutPoolTime = runWithoutPooling();
        printComparison(withPoolTime, withoutPoolTime);
    }

    // BENCHMARK 1: With Object Pooling
    private static long runWithPooling() {
        printSectionHeader("BENCHMARK 1: WITH OBJECT POOLING");

        ObjectPool pool = new ObjectPool(POOL_SIZE);
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);

        String startTime = LocalDateTime.now().format(TIMESTAMP_FMT);
        long startNanos = System.nanoTime();

        System.out.printf("  Start Time: %s%n", startTime);
        System.out.printf("  Submitting %,d requests...%n%n", TOTAL_REQUESTS);

        for (int i = 1; i <= TOTAL_REQUESTS; i++) {
            boolean verbose = (i <= VERBOSE_LIMIT);
            executor.submit(new RequestTask(i, pool, verbose));
        }

        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.MINUTES)) {
                System.err.println("  [WARNING] Executor did not terminate in time!");
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        long endNanos = System.nanoTime();
        String endTime = LocalDateTime.now().format(TIMESTAMP_FMT);
        long elapsedMs = (endNanos - startNanos) / 1_000_000;

        System.out.printf("%n  ... (remaining %,d requests processed silently)%n%n",
                TOTAL_REQUESTS - VERBOSE_LIMIT);
        System.out.printf("  End Time   : %s%n", endTime);
        System.out.printf("  Pool Stats : %d objects served %,d borrows (avg %.0f reuses/object)%n",
                pool.getPoolSize(), pool.getBorrowCount(),
                (double) pool.getBorrowCount() / pool.getPoolSize());
        System.out.printf("  ✓ Total Execution Time (WITH pooling): %,d ms%n", elapsedMs);

        printDivider();
        return elapsedMs;
    }

    // BENCHMARK 2: Without Object Pooling — creates a new object per request
    private static long runWithoutPooling() {
        printSectionHeader("BENCHMARK 2: WITHOUT OBJECT POOLING (new object per request)");

        ExecutorService executor = Executors.newFixedThreadPool(THREAD_POOL_SIZE);

        String startTime = LocalDateTime.now().format(TIMESTAMP_FMT);
        long startNanos = System.nanoTime();

        System.out.printf("  Start Time: %s%n", startTime);
        System.out.printf("  Submitting %,d requests (each creates a NEW object)...%n%n", TOTAL_REQUESTS);

        for (int i = 1; i <= TOTAL_REQUESTS; i++) {
            final int requestId = i;
            final boolean verbose = (i <= VERBOSE_LIMIT);

            executor.submit(() -> {
                ReusableObject obj = new ReusableObject(requestId);

                if (verbose) {
                    System.out.printf("  [Request #%05d] Created NEW %-12s | Thread: %s%n",
                            requestId, obj.getObjectId(), Thread.currentThread().getName());
                }

                obj.processRequest(requestId);
            });
        }

        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.MINUTES)) {
                System.err.println("  [WARNING] Executor did not terminate in time!");
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        long endNanos = System.nanoTime();
        String endTime = LocalDateTime.now().format(TIMESTAMP_FMT);
        long elapsedMs = (endNanos - startNanos) / 1_000_000;

        System.out.printf("%n  ... (remaining %,d requests processed silently)%n%n",
                TOTAL_REQUESTS - VERBOSE_LIMIT);
        System.out.printf("  End Time   : %s%n", endTime);
        System.out.printf("  Objects Created: %,d (all unique, all garbage collected)%n", TOTAL_REQUESTS);
        System.out.printf("  ✗ Total Execution Time (WITHOUT pooling): %,d ms%n", elapsedMs);

        printDivider();
        return elapsedMs;
    }

    // Comparison Report
    private static void printComparison(long withPoolMs, long withoutPoolMs) {
        System.out.println();
        System.out.println("  ╔══════════════════════════════════════════════════════════╗");
        System.out.println("  ║            PERFORMANCE COMPARISON REPORT                ║");
        System.out.println("  ╠══════════════════════════════════════════════════════════╣");
        System.out.printf("  ║  WITH Object Pooling    : %,8d ms                    ║%n", withPoolMs);
        System.out.printf("  ║  WITHOUT Object Pooling : %,8d ms                    ║%n", withoutPoolMs);
        System.out.println("  ╠══════════════════════════════════════════════════════════╣");

        long diff = withoutPoolMs - withPoolMs;
        if (diff > 0) {
            double speedup = (double) withoutPoolMs / withPoolMs;
            System.out.printf("  ║  Pooling saved           : %,8d ms                  ║%n", diff);
            System.out.printf("  ║  Speedup factor          : %.2fx faster               ║%n", speedup);
            System.out.println("  ║                                                          ║");
            System.out.println("  ║  ✓ Object Pooling is FASTER for this workload.           ║");
        } else if (diff < 0) {
            System.out.printf("  ║  Difference              : %,8d ms                  ║%n", Math.abs(diff));
            System.out.println("  ║                                                          ║");
            System.out.println("  ║  Note: Pooling overhead exceeded object creation cost.   ║");
            System.out.println("  ║  This can happen with very lightweight objects.           ║");
        } else {
            System.out.println("  ║  Result: Both approaches took the same time.             ║");
        }

        System.out.println("  ╠══════════════════════════════════════════════════════════╣");
        System.out.printf("  ║  Objects created (pooled)     : %,8d                 ║%n", POOL_SIZE);
        System.out.printf("  ║  Objects created (no pooling) : %,8d                 ║%n", TOTAL_REQUESTS);
        System.out.printf("  ║  Memory savings (objects)     : %,8d fewer objects    ║%n", TOTAL_REQUESTS - POOL_SIZE);
        System.out.println("  ╚══════════════════════════════════════════════════════════╝");
        System.out.println();
    }

    // Console formatting helpers

    private static void printBanner() {
        System.out.println();
        System.out.println("  ╔══════════════════════════════════════════════════════════╗");
        System.out.println("  ║     HIGH-THROUGHPUT API SIMULATION SYSTEM               ║");
        System.out.println("  ║     Object Pooling + Multithreading Demo                ║");
        System.out.println("  ╚══════════════════════════════════════════════════════════╝");
        System.out.println();
    }

    private static void printSectionHeader(String title) {
        System.out.println();
        System.out.println("  ┌──────────────────────────────────────────────────────────┐");
        System.out.printf("  │  %s%n", title);
        System.out.println("  └──────────────────────────────────────────────────────────┘");
    }

    private static void printDivider() {
        System.out.println("  ──────────────────────────────────────────────────────────");
    }
}
