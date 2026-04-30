// Runnable task representing a single API request. Borrows from pool → processes → returns.
public class RequestTask implements Runnable {

    private final int requestId;
    private final ObjectPool objectPool;
    private final boolean verbose;

    public RequestTask(int requestId, ObjectPool objectPool, boolean verbose) {
        this.requestId = requestId;
        this.objectPool = objectPool;
        this.verbose = verbose;
    }

    @Override
    public void run() {
        ReusableObject obj = null;
        try {
            obj = objectPool.getObject();

            if (verbose) {
                System.out.printf("  [Request #%05d] Using %-8s | Thread: %s%n",
                        requestId, obj.getObjectId(), Thread.currentThread().getName());
            }

            obj.processRequest(requestId);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.printf("  [Request #%05d] Interrupted!%n", requestId);
        } finally {
            // Always return object to pool
            if (obj != null) {
                objectPool.releaseObject(obj);
            }
        }
    }
}
