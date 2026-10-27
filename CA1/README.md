# F05-CA1: Autonomous Vehicle Project

## Architecture

The project architecture is divided into three main packages:

- `sensor`: Defines interfaces for speed, obstacle distance, and lane deviation sensors. `SensorSnapshot` stores real-time sensor readings at a specific moment and can report sensor failures.
- `core`: Contains the main vehicle control logic.
- `exception`: Defines exceptions related to invalid gear shifts and sensor failures.

`AutoDriver` acts as the main coordinator. It reads sensor data, manages steering, adaptive cruise control, and braking, and switches to a safe mode in case of sensor failure.

## Class Logic

- **`GearBox`**: Implements a state machine for the `P`, `R`, `N`, and `D` gear positions. Gear transitions depend on the vehicle's current speed, and invalid transitions throw exceptions.
- **`SteeringController`**: Maintains the steering angle within `-450°` to `+450°`, limits changes to `60°` per tick, reduces the steering range to `±90°` at speeds above `120 km/h`, and supports automatic steering centering.
- **`BrakeController`**: Manages brake pressure, caps it at `100%`, simulates ABS using alternating `60%` and `90%` pressure pulses, and supports emergency braking.
- **`AdaptiveCruise`**: Calculates the safe following distance as half the vehicle's speed in km/h, expressed in meters. Depending on the distance to the vehicle ahead, it gradually accelerates, maintains speed, brakes, or applies emergency braking. Hysteresis prevents rapid switching between acceleration and braking.
- **`AutoDriver`**: Corrects lane deviations greater than `0.5 meters` through steering adjustments. In case of sensor failure, it centers the steering wheel and applies gentle braking.

## Tests

Run with `mvn test`. Tests live in `src/test/java/autopilot/core`, one file per class.

**Naming convention:** `methodName_stateUnderTest_expectedBehavior`
(e.g. `changeTo_illegalTransition_throwsIllegalGearChangeException`).

**Parameter sources:**

| Source | Used for |
|---|---|
| `@CsvFileSource` | `GearBox.changeTo` transition table (`src/test/resources/gearbox/*.csv`) |
| `@CsvSource` | `SteeringController.update`/`selfCenter`, `BrakeController.apply`, `AdaptiveCruise.safeDistanceFor` |
| `@MethodSource` | `AdaptiveCruise.update` decisions, `AutoDriver.tick` sensor failures |
| `@EnumSource` | `BrakeController.emergencyBrake`, `GearBox.changeTo` (same gear) |
| `@ValueSource` | invalid (negative / NaN / infinite) inputs of every method |

**AutoDriverTest fixes:** unclear names (`test1`), magic numbers, sensors and driver rebuilt in every
test, duplicated lane / sensor-failure tests (now parameterized), and five assertions per test
(now one assertion against a whole expected `DriveResult`).

**Notes:** `AdaptiveCruise.proportionalBrake`'s `safeDistance == 0.0` branch is unreachable
(at 0 km/h every distance is already an emergency or above the safe distance).
`GearBox` never allows a shift back into `P`, nor `D -> N` or `N -> R`; the tests document this behavior.
