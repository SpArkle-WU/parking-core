package cn.parkops.agent.client;

public class ParkingCoreException extends RuntimeException {
    private final int status;

    public ParkingCoreException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() { return status; }
}
