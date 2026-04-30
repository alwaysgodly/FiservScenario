// Represents a reusable API handler object that gets pooled instead of being created per-request.
public class ReusableObject {

    private final String objectId;
    private boolean inUse;

    public ReusableObject(int id) {
        this.objectId = String.format("OBJ-%03d", id);
        this.inUse = false;

        // Simulate expensive initialization (DB connection, socket setup, etc.)
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Simulates processing an API request
    public void processRequest(int requestId) {
        try {
            Thread.sleep(5);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public String getObjectId() {
        return objectId;
    }

    public boolean isInUse() {
        return inUse;
    }

    public void setInUse(boolean inUse) {
        this.inUse = inUse;
    }

    @Override
    public String toString() {
        return objectId;
    }
}
