import java.time.LocalDateTime;

/** One parking session, from entry to exit. */
public class Ticket {
    private final int number;
    private final String plate;
    private final Rates.VehicleType type;
    private final String slot;
    private final LocalDateTime timeIn;
    private LocalDateTime timeOut;
    private int feePaid;
    private boolean lostTicket;

    public Ticket(int number, String plate, Rates.VehicleType type, String slot, LocalDateTime timeIn) {
        this.number = number;
        this.plate = plate;
        this.type = type;
        this.slot = slot;
        this.timeIn = timeIn;
    }

    public void close(LocalDateTime out, boolean lost) {
        if (timeOut != null) throw new IllegalStateException("Ticket " + number + " is already closed.");
        this.lostTicket = lost;
        this.feePaid = Rates.fee(type, timeIn, out, lost);
        this.timeOut = out;
    }

    public boolean isOpen() { return timeOut == null; }
    public int getNumber() { return number; }
    public String getPlate() { return plate; }
    public Rates.VehicleType getType() { return type; }
    public String getSlot() { return slot; }
    public LocalDateTime getTimeIn() { return timeIn; }
    public LocalDateTime getTimeOut() { return timeOut; }
    public int getFeePaid() { return feePaid; }
    public boolean isLostTicket() { return lostTicket; }
}
