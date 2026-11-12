# Airplane Simulator

1. A new aircraft starts in `GROUNDED` state.
2. `prepareForTakeoff()` checks that the engine is operational, enough fuel is
   available, and a route is available. On success, the state becomes `READY`.
3. `takeOff()` starts the engine, retracts the landing gear, and changes the
   state to `IN_FLIGHT`.
4. `cruise(amount)` consumes fuel. If the engine is no longer operational, the
   aircraft makes an emergency landing. A fuel-consumption failure also causes
   an emergency landing and is reported as a `FlightException`.
5. `land()` and `emergencyLand()` deploy the landing gear, stop the engine,
   and change the state to `LANDED`.

An invalid lifecycle operation (for example, calling `takeOff()` before
preparation) throws `FlightException`.

- `FlightException` is an unchecked exception.
- `IllegalArgumentException` is used for invalid numeric input.
- `Engine.fail()` can simulate an engine failure during a flight.
- `NavigationSystem.setRouteAvailable(...)` can change route availability.
- Mockito and JUnit 5 dependencies are already configured with test scope in `pom.xml`.

## Tests

Run with `mvn test`. All tests are in `src/test/java/airplane/AircraftTest.java`.

**Naming convention:** `methodName_stateUnderTest_expectedBehavior`
(e.g. `takeOff_engineFailsToStart_abortsWithoutRetractingGear`).

All four components are created with `mock()` in `@BeforeEach`, so every test controls
how the parts behave (stubs) and checks what `Aircraft` did to them (mocks).

| Mockito feature | Where |
|---|---|
| `mock()` | `setUp`, all four components |
| `when()` / `thenReturn()` | preflight checks (`isOperational`, `hasEnoughFuel`, `isRouteAvailable`) |
| `thenThrow()` | fuel gauge failing during `prepareForTakeoff` |
| `doNothing()` | successful `start`/`retract`, first fuel leg before `doThrow` |
| `verify()` | engine started, gear retracted/deployed, checks skipped with `never()` |
| `times()` | fuel consumed on each cruise leg, exactly one `deploy`/`stop` on landing |
| `any()` | `consumeFuel(any(Double.class))` when the amount doesn't matter |
| `reset()` | clearing takeoff interactions so the landing test checks only `land()` |

`thenThrow()` works only for methods that return a value; void methods (`start`, `consumeFuel`)
are stubbed with `doThrow()` / `doNothing()` instead.
