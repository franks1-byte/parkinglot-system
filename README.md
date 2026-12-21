# Pay Parking System (Java)

A console app for a pay-parking lot. It records vehicles coming in and out, assigns slots, computes the fee, and makes the cashier's end-of-day report.

**Type:** Business · Java 17+

## Fee rules (sample, editable in `Rates.java`)
| Vehicle | First 3 hours | Each extra hour | Overnight |
|---|---|---|---|
| Motorcycle | ₱20 | ₱10 | ₱100 |
| Car / SUV | ₱50 | ₱20 | ₱300 |
| Van / Light truck | ₱80 | ₱30 | ₱400 |

- 15-minute **grace period** is free
- Any part of an hour counts as a full hour
- **Overnight:** added each time the vehicle stays past 2:00 AM
- **Lost ticket:** +₱200

## Features
- Vehicle IN by plate number. Slots are assigned per vehicle type (moto M01–M10, car C01–C20, van V01–V04)
- Rejects duplicate plates, and tells you when the lot is full for that vehicle type
- Vehicle OUT by plate or ticket number: shows time parked, nights, fee, and change from the cash paid
- List of vehicles parked now, with the fee so far; search a plate's history
- **Cashier report:** exits and money per vehicle type, free (grace) exits, lost tickets. Saved to a text file
- "Move clock forward" option so you can test long stays without waiting
- `RatesTest.java`: 14 checks of the fee rules (no JUnit needed)

## Run it
**IntelliJ:** open the folder, mark `src` as Sources Root, run `ParkingLot.main()`.

**Terminal:**
```bash
javac -d out src/*.java
java -cp out ParkingLot
java -cp out RatesTest
```

---
Made by John Francis. "Parkada CDO" is a sample name, and the rates are examples.
