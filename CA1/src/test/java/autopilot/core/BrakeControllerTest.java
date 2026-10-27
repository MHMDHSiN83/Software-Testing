package autopilot.core;

import autopilot.core.GearBox.Gear;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrakeControllerTest {

    private static final double MAX_PRESSURE = 100.0;
    private static final double ABS_HIGH_PULSE = 90.0;
    private static final double ABS_LOW_PULSE = 60.0;
    private static final double SOFT_PRESSURE = 50.0;
    private static final double HARD_PRESSURE = 95.0;
    private static final double HIGHWAY_SPEED_KMH = 100.0;

    private BrakeController brakes;

    @BeforeEach
    void setUp() {
        brakes = new BrakeController();
    }

    @ParameterizedTest(name = "{0}% at {1} km/h -> {2}%")
    @CsvSource({
            "0.0,   50.0,  0.0",
            "50.0,  50.0,  50.0",
            "80.0,  100.0, 80.0",
            "100.0, 30.0,  100.0",
            "100.0, 0.0,   100.0",
            "150.0, 20.0,  100.0"
    })
    void apply_absNotTriggered_returnsRequestedPressureCappedAtMax(double requestedPressure, double speedKmh,
                                                                  double expectedPressure) {
        double pressure = brakes.apply(requestedPressure, speedKmh, Gear.D);

        assertEquals(expectedPressure, pressure);
    }

    @ParameterizedTest(name = "{0}% at {1} km/h")
    @CsvSource({
            "80.1,  30.1",
            "100.0, 120.0",
            "150.0, 50.0"
    })
    void apply_hardBrakingAboveAbsSpeed_startsWithHighAbsPulse(double requestedPressure, double speedKmh) {
        double pressure = brakes.apply(requestedPressure, speedKmh, Gear.D);

        assertEquals(ABS_HIGH_PULSE, pressure);
    }

    @Test
    void apply_repeatedHardBraking_alternatesAbsPulses() {
        List<Double> pressures = List.of(
                brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D),
                brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D),
                brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D),
                brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D));

        assertIterableEquals(List.of(ABS_HIGH_PULSE, ABS_LOW_PULSE, ABS_HIGH_PULSE, ABS_LOW_PULSE), pressures);
    }

    @Test
    void apply_softBrakingInterruptsAbs_restartsAbsWithHighPulse() {
        brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D);
        brakes.apply(SOFT_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D);

        double pressure = brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D);

        assertEquals(ABS_HIGH_PULSE, pressure);
    }

    @ParameterizedTest
    @EnumSource(value = Gear.class, names = "P", mode = EnumSource.Mode.EXCLUDE)
    void apply_gearOtherThanPark_brakesWithRequestedPressure(Gear gear) {
        double pressure = brakes.apply(SOFT_PRESSURE, HIGHWAY_SPEED_KMH, gear);

        assertEquals(SOFT_PRESSURE, pressure);
    }

    @Test
    void apply_parkGear_throwsIllegalStateException() {
        assertThrows(IllegalStateException.class, () -> brakes.apply(SOFT_PRESSURE, 0.0, Gear.P));
    }

    @Test
    void apply_nullGear_throwsNullPointerException() {
        assertThrows(NullPointerException.class, () -> brakes.apply(SOFT_PRESSURE, HIGHWAY_SPEED_KMH, null));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void apply_invalidPressure_throwsIllegalArgumentException(double invalidPressure) {
        assertThrows(IllegalArgumentException.class,
                () -> brakes.apply(invalidPressure, HIGHWAY_SPEED_KMH, Gear.D));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void apply_invalidSpeed_throwsIllegalArgumentException(double invalidSpeedKmh) {
        assertThrows(IllegalArgumentException.class, () -> brakes.apply(SOFT_PRESSURE, invalidSpeedKmh, Gear.D));
    }

    @Test
    void apply_afterEmergencyBrake_keepsWarningActive() {
        brakes.emergencyBrake(Gear.D);

        brakes.apply(SOFT_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D);

        assertTrue(brakes.isWarningActive());
    }

    @ParameterizedTest
    @EnumSource(value = Gear.class, names = "P", mode = EnumSource.Mode.EXCLUDE)
    void emergencyBrake_gearOtherThanPark_appliesMaxPressure(Gear gear) {
        brakes.emergencyBrake(gear);

        assertEquals(MAX_PRESSURE, brakes.getPressure());
    }

    @ParameterizedTest
    @EnumSource(value = Gear.class, names = "P", mode = EnumSource.Mode.EXCLUDE)
    void emergencyBrake_gearOtherThanPark_activatesWarning(Gear gear) {
        brakes.emergencyBrake(gear);

        assertTrue(brakes.isWarningActive());
    }

    @Test
    void emergencyBrake_duringAbsPulsing_restartsAbsWithHighPulse() {
        brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D);
        brakes.emergencyBrake(Gear.D);

        double pressure = brakes.apply(HARD_PRESSURE, HIGHWAY_SPEED_KMH, Gear.D);

        assertEquals(ABS_HIGH_PULSE, pressure);
    }

    @Test
    void emergencyBrake_parkGear_throwsIllegalStateException() {
        assertThrows(IllegalStateException.class, () -> brakes.emergencyBrake(Gear.P));
    }

    @Test
    void emergencyBrake_parkGear_leavesWarningInactive() {
        assertThrows(IllegalStateException.class, () -> brakes.emergencyBrake(Gear.P));

        assertFalse(brakes.isWarningActive());
    }

    @Test
    void emergencyBrake_nullGear_throwsNullPointerException() {
        assertThrows(NullPointerException.class, () -> brakes.emergencyBrake(null));
    }
}
