import java.time.LocalDateTime;

/**
 * Plain-Java checks for the fee rules (no JUnit needed).
 * Run:  java -cp out RatesTest
 */
public class RatesTest {
    private static int passed = 0, failed = 0;

    public static void main(String[] args) {
        LocalDateTime in = LocalDateTime.of(2026, 12, 21, 10, 0);
        Rates.VehicleType car = Rates.VehicleType.CAR, moto = Rates.VehicleType.MOTORCYCLE;

        check("grace 15 min is free", Rates.fee(car, in, in.plusMinutes(15), false), 0);
        check("16 min = flat 3h", Rates.fee(car, in, in.plusMinutes(16), false), 50);
        check("exactly 3h = flat", Rates.fee(car, in, in.plusHours(3), false), 50);
        check("3h 1m = flat + 1 hour", Rates.fee(car, in, in.plusHours(3).plusMinutes(1), false), 70);
        check("5h 10m car = 50 + 3x20", Rates.fee(car, in, in.plusHours(5).plusMinutes(10), false), 110);
        check("moto 2h", Rates.fee(moto, in, in.plusHours(2), false), 20);
        check("lost ticket within grace", Rates.fee(car, in, in.plusMinutes(5), true), 200);
        LocalDateTime night = LocalDateTime.of(2026, 12, 21, 20, 0);
        check("overnight count 8PM->9AM", Rates.overnights(night, night.plusHours(13)), 1);
        check("overnight car 8PM->9AM = 50 + 10x20 + 300", Rates.fee(car, night, night.plusHours(13), false), 550);
        check("no overnight 8PM->1:59AM", Rates.overnights(night, night.plusHours(5).plusMinutes(59)), 0);
        check("two nights", Rates.overnights(night, night.plusDays(2)), 2);
        try {
            Rates.fee(car, in, in.minusMinutes(1), false);
            fail("exit before entry should throw");
        } catch (IllegalArgumentException e) { passed++; }

        ParkingLot lot = new ParkingLot();
        lot.park("nbc-1234", car, in);
        try { lot.park("NBC 1234", car, in); fail("duplicate plate should be rejected"); } catch (IllegalArgumentException e) { passed++; }
        for (int i = 0; i < 3; i++) lot.park("VAN" + i + "00", Rates.VehicleType.VAN_TRUCK, in);
        lot.park("VAN900", Rates.VehicleType.VAN_TRUCK, in);
        try { lot.park("VAN999", Rates.VehicleType.VAN_TRUCK, in); fail("5th van should not fit (4 slots)"); } catch (IllegalStateException e) { passed++; }

        System.out.printf("%d passed, %d failed%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    static void check(String name, int got, int want) {
        if (got == want) passed++; else fail(name + ": got " + got + ", want " + want);
    }
    static void fail(String msg) { failed++; System.out.println("FAIL " + msg); }
}
