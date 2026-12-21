import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;

/**
 * Pay Parking System - entry/exit with plate numbers, slot assignment per vehicle type,
 * fee computation (flat first 3 hours, per-hour after, grace period, overnight, lost ticket),
 * live occupancy and an end-of-day cashier report.
 *
 * Author: John Francis
 */
public class ParkingLot {
    private static final DateTimeFormatter T = DateTimeFormatter.ofPattern("MMM d, h:mm a");
    private final Map<Rates.VehicleType, List<String>> slots = new EnumMap<>(Rates.VehicleType.class);
    private final List<Ticket> tickets = new ArrayList<>();
    private final Scanner in = new Scanner(System.in);
    private int nextTicket = 1001;
    /** Minutes added to the clock; lets you test long stays without waiting. */
    private long clockOffsetMinutes = 0;

    public static void main(String[] args) {
        new ParkingLot().run();
    }

    ParkingLot() {
        slots.put(Rates.VehicleType.MOTORCYCLE, makeSlots("M", 10));
        slots.put(Rates.VehicleType.CAR, makeSlots("C", 20));
        slots.put(Rates.VehicleType.VAN_TRUCK, makeSlots("V", 4));
    }

    private static List<String> makeSlots(String prefix, int n) {
        List<String> l = new ArrayList<>();
        for (int i = 1; i <= n; i++) l.add(prefix + String.format("%02d", i));
        return l;
    }

    private LocalDateTime now() { return LocalDateTime.now().plusMinutes(clockOffsetMinutes); }

    private void run() {
        loadSample();
        System.out.println("=============================================");
        System.out.println("   PARKADA CDO - Pay Parking System (sample)");
        System.out.println("=============================================");
        while (true) {
            System.out.println();
            System.out.println("Clock: " + now().format(T) + "   " + occupancyLine());
            System.out.println("[1] Vehicle IN          [2] Vehicle OUT (pay)");
            System.out.println("[3] Parked now          [4] Find by plate");
            System.out.println("[5] Rates               [6] End-of-day report");
            System.out.println("[7] Move clock forward (test)   [0] Exit");
            switch (readInt("Choose: ", 0, 7)) {
                case 1 -> vehicleIn();
                case 2 -> vehicleOut();
                case 3 -> parkedNow();
                case 4 -> findPlate();
                case 5 -> showRates();
                case 6 -> report();
                case 7 -> { clockOffsetMinutes += readInt("Minutes to move forward: ", 1, 60 * 72); }
                case 0 -> { System.out.println("Ingat sa biyahe!"); return; }
                default -> { }
            }
        }
    }

    // ---------- core operations (also used by tests/sample) ----------

    Ticket park(String plate, Rates.VehicleType type, LocalDateTime at) {
        String p = normalize(plate);
        if (p.length() < 3) throw new IllegalArgumentException("Plate number looks too short.");
        if (findOpen(p).isPresent()) throw new IllegalArgumentException(p + " is already inside (ticket " + findOpen(p).get().getNumber() + ").");
        String slot = freeSlot(type).orElseThrow(() -> new IllegalStateException("No free " + type.label + " slots. Lot is full for this type."));
        Ticket t = new Ticket(nextTicket++, p, type, slot, at);
        tickets.add(t);
        return t;
    }

    Optional<Ticket> findOpen(String plate) {
        String p = normalize(plate);
        return tickets.stream().filter(t -> t.isOpen() && t.getPlate().equals(p)).findFirst();
    }

    Optional<String> freeSlot(Rates.VehicleType type) {
        List<String> used = tickets.stream().filter(Ticket::isOpen).map(Ticket::getSlot).toList();
        return slots.get(type).stream().filter(s -> !used.contains(s)).findFirst();
    }

    static String normalize(String plate) { return plate.toUpperCase().replaceAll("[^A-Z0-9]", ""); }

    // ---------- menu actions ----------

    private void vehicleIn() {
        String plate = readLine("Plate no.: ");
        Rates.VehicleType type = pickType();
        try {
            Ticket t = park(plate, type, now());
            System.out.printf("TICKET #%d | %s | %s | slot %s | in %s%n", t.getNumber(), t.getPlate(), type.label, t.getSlot(), t.getTimeIn().format(T));
            System.out.println("Hand the ticket to the driver. Lost ticket penalty: P" + Rates.LOST_TICKET_PENALTY);
        } catch (RuntimeException e) {
            System.out.println("Cannot park: " + e.getMessage());
        }
    }

    private void vehicleOut() {
        String plate = readLine("Plate no. (or ticket #): ");
        Optional<Ticket> found = plate.matches("\\d+")
                ? tickets.stream().filter(t -> t.isOpen() && t.getNumber() == Integer.parseInt(plate)).findFirst()
                : findOpen(plate);
        if (found.isEmpty()) { System.out.println("No parked vehicle found for " + plate + "."); return; }
        Ticket t = found.get();
        boolean lost = readYesNo("Lost ticket? (y/n): ");
        LocalDateTime out = now();
        int fee = Rates.fee(t.getType(), t.getTimeIn(), out, lost);
        long mins = Duration.between(t.getTimeIn(), out).toMinutes();
        System.out.printf("%s | in %s | %dh %02dm | overnight x%d%s%n", t.getPlate(), t.getTimeIn().format(T), mins / 60, mins % 60,
                Rates.overnights(t.getTimeIn(), out), lost ? " | LOST TICKET" : "");
        System.out.println("AMOUNT DUE: " + peso(fee));
        if (fee > 0) {
            int cash = readInt("Cash received: ", fee, 100_000);
            System.out.println("Change: " + peso(cash - fee));
        } else {
            System.out.println("Within " + Rates.GRACE_MINUTES + "-minute grace period - free.");
        }
        t.close(out, lost);
        System.out.println("Gate open. Slot " + t.getSlot() + " is free.");
    }

    private void parkedNow() {
        List<Ticket> open = tickets.stream().filter(Ticket::isOpen).toList();
        if (open.isEmpty()) { System.out.println("Lot is empty."); return; }
        String f = "%-7s %-10s %-18s %-5s %-16s %8s %10s%n";
        System.out.printf(f, "Ticket", "Plate", "Type", "Slot", "In", "Hours", "Fee now");
        for (Ticket t : open) {
            long mins = Duration.between(t.getTimeIn(), now()).toMinutes();
            System.out.printf(f, t.getNumber(), t.getPlate(), t.getType().label, t.getSlot(), t.getTimeIn().format(T),
                    String.format("%.1f", mins / 60.0), peso(Rates.fee(t.getType(), t.getTimeIn(), now(), false)));
        }
    }

    private void findPlate() {
        String p = normalize(readLine("Plate no.: "));
        List<Ticket> hist = tickets.stream().filter(t -> t.getPlate().equals(p)).toList();
        if (hist.isEmpty()) { System.out.println("No record for " + p); return; }
        for (Ticket t : hist) {
            System.out.printf("#%d %s slot %s in %s %s%n", t.getNumber(), t.getType().label, t.getSlot(), t.getTimeIn().format(T),
                    t.isOpen() ? "(STILL PARKED)" : "out " + t.getTimeOut().format(T) + " paid " + peso(t.getFeePaid()));
        }
    }

    private void showRates() {
        System.out.printf("%-20s %10s %12s %12s%n", "Vehicle", "First 3h", "Succ. hour", "Overnight");
        for (Rates.VehicleType v : Rates.VehicleType.values()) {
            System.out.printf("%-20s %10s %12s %12s%n", v.label, peso(v.flat3h), peso(v.perHour), peso(v.overnight));
        }
        System.out.printf("Grace period %d min free | Lost ticket +%s | Overnight = stayed past %d:00 AM%n",
                Rates.GRACE_MINUTES, peso(Rates.LOST_TICKET_PENALTY), Rates.OVERNIGHT_CUTOFF_HOUR);
    }

    private void report() {
        LocalDate today = now().toLocalDate();
        List<Ticket> out = tickets.stream().filter(t -> !t.isOpen() && t.getTimeOut().toLocalDate().equals(today)).toList();
        Map<String, int[]> byType = new LinkedHashMap<>();
        for (Rates.VehicleType v : Rates.VehicleType.values()) byType.put(v.label, new int[2]);
        out.forEach(t -> { int[] a = byType.get(t.getType().label); a[0]++; a[1] += t.getFeePaid(); });
        int total = out.stream().mapToInt(Ticket::getFeePaid).sum();
        long lost = out.stream().filter(Ticket::isLostTicket).count();
        long free = out.stream().filter(t -> t.getFeePaid() == 0).count();
        StringBuilder sb = new StringBuilder();
        sb.append("CASHIER REPORT - ").append(today).append("\n").append("-".repeat(44)).append("\n");
        byType.forEach((k, v) -> sb.append(String.format("%-22s %4d veh. %12s%n", k, v[0], peso(v[1]))));
        sb.append("-".repeat(44)).append("\n");
        sb.append(String.format("%-22s %4d      %12s%n", "TOTAL EXITS", out.size(), peso(total)));
        sb.append(String.format("Grace (free) exits: %d | Lost tickets: %d%n", free, lost));
        sb.append(String.format("Still parked: %d%n", tickets.stream().filter(Ticket::isOpen).count()));
        System.out.print(sb);
        if (readYesNo("Save report? (y/n): ")) {
            try {
                Path f = Path.of("parking-report-" + today + ".txt");
                Files.writeString(f, sb.toString());
                System.out.println("Saved " + f);
            } catch (IOException e) {
                System.out.println("Could not save: " + e.getMessage());
            }
        }
    }

    private String occupancyLine() {
        StringBuilder sb = new StringBuilder("Free: ");
        for (Rates.VehicleType v : Rates.VehicleType.values()) {
            long used = tickets.stream().filter(t -> t.isOpen() && t.getType() == v).count();
            sb.append(v == Rates.VehicleType.MOTORCYCLE ? "moto " : v == Rates.VehicleType.CAR ? "car " : "van ")
              .append(slots.get(v).size() - used).append("/").append(slots.get(v).size()).append("  ");
        }
        return sb.toString().trim();
    }

    private void loadSample() {
        LocalDateTime n = now();
        park("NBC 1234", Rates.VehicleType.CAR, n.minusMinutes(50));
        park("ABC 5678", Rates.VehicleType.CAR, n.minusHours(5).minusMinutes(10));
        park("1234 KM", Rates.VehicleType.MOTORCYCLE, n.minusMinutes(130));
        park("XYZ 9087", Rates.VehicleType.VAN_TRUCK, n.minusHours(26));
    }

    // ---------- helpers ----------
    private Rates.VehicleType pickType() {
        Rates.VehicleType[] vs = Rates.VehicleType.values();
        for (int i = 0; i < vs.length; i++) System.out.printf("[%d] %s%n", i + 1, vs[i].label);
        return vs[readInt("Type: ", 1, vs.length) - 1];
    }

    private String readLine(String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!in.hasNextLine()) System.exit(0);
            String s = in.nextLine().trim();
            if (!s.isEmpty()) return s;
        }
    }

    private int readInt(String prompt, int min, int max) {
        while (true) {
            try {
                int v = Integer.parseInt(readLine(prompt).replace(",", ""));
                if (v >= min && v <= max) return v;
            } catch (NumberFormatException ignored) { }
            System.out.println("Enter a number from " + min + " to " + max + ".");
        }
    }

    private boolean readYesNo(String prompt) { return readLine(prompt).toLowerCase().startsWith("y"); }
    static String peso(int v) { return "P" + String.format("%,d", v); }
}
