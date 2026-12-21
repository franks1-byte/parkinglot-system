import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Parking fee rules. Kept in one place so they are easy to test and change.
 *
 * Sample rules (like many mall / downtown lots):
 *  - First 3 hours: flat rate
 *  - Every succeeding hour (or part of it): per-hour rate
 *  - Grace period: leave within 15 minutes = free
 *  - Overnight: each time the car stays past 2:00 AM, add an overnight fee
 *  - Lost ticket: fixed penalty on top of the computed fee
 */
public final class Rates {
    public enum VehicleType {
        MOTORCYCLE("Motorcycle", 20, 10, 100),
        CAR("Car / SUV", 50, 20, 300),
        VAN_TRUCK("Van / Light truck", 80, 30, 400);

        final String label;
        final int flat3h;
        final int perHour;
        final int overnight;

        VehicleType(String label, int flat3h, int perHour, int overnight) {
            this.label = label;
            this.flat3h = flat3h;
            this.perHour = perHour;
            this.overnight = overnight;
        }
    }

    public static final int GRACE_MINUTES = 15;
    public static final int LOST_TICKET_PENALTY = 200;
    public static final int OVERNIGHT_CUTOFF_HOUR = 2;   // 2:00 AM

    private Rates() { }

    public static int fee(VehicleType type, LocalDateTime in, LocalDateTime out, boolean lostTicket) {
        if (out.isBefore(in)) throw new IllegalArgumentException("Exit time is before entry time.");
        long minutes = Duration.between(in, out).toMinutes();
        int fee;
        if (minutes <= GRACE_MINUTES) {
            fee = 0;
        } else {
            long hours = (minutes + 59) / 60;                 // any part of an hour counts
            fee = type.flat3h + (int) Math.max(0, hours - 3) * type.perHour;
        }
        fee += overnights(in, out) * type.overnight;
        if (lostTicket) fee += LOST_TICKET_PENALTY;
        return fee;
    }

    /** How many 2:00 AM marks the car stayed past. */
    public static int overnights(LocalDateTime in, LocalDateTime out) {
        int count = 0;
        LocalDateTime mark = in.toLocalDate().atTime(OVERNIGHT_CUTOFF_HOUR, 0);
        if (!mark.isAfter(in)) mark = mark.plusDays(1);
        while (!mark.isAfter(out)) {
            count++;
            mark = mark.plusDays(1);
        }
        return count;
    }
}
