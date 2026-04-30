import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

// Thread-safe object pool using BlockingQueue. Threads block automatically when pool is empty.
public class ObjectPool {

    private final BlockingQueue<ReusableObject> pool;
    private final int poolSize;
    private final AtomicInteger borrowCount = new AtomicInteger(0);

    public ObjectPool(int size) {
        this.poolSize = size;
        this.pool = new LinkedBlockingQueue<>(size);

        // Pre-create all objects upfront — pay creation cost once at startup
        for (int i = 1; i <= size; i++) {
            pool.offer(new ReusableObject(i));
        }

        System.out.printf("  [Pool] Initialized with %d reusable objects%n", size);
    }

    // Borrow an object (blocks if pool is empty)
    public ReusableObject getObject() throws InterruptedException {
        ReusableObject obj = pool.take();
        obj.setInUse(true);
        borrowCount.incrementAndGet();
        return obj;
    }

    // Return an object back to the pool for reuse
    public void releaseObject(ReusableObject obj) {
        obj.setInUse(false);
        pool.offer(obj);
    }

    public int getBorrowCount() {
        return borrowCount.get();
    }

    public int getPoolSize() {
        return poolSize;
    }

    public int getAvailableCount() {
        return pool.size();
    }
}
