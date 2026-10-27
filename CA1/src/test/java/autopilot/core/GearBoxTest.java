package autopilot.core;

import autopilot.core.GearBox.Gear;
import autopilot.exception.IllegalGearChangeException;
import autopilot.exception.SensorFailureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GearBoxTest {

    private static final double STANDSTILL_KMH = 0.0;
    private static final double CRUISING_SPEED_KMH = 40.0;

    // Legal paths (at standstill) used to bring a fresh gearbox from P into the gear under test.
    private static final Map<Gear, List<Gear>> SHIFT_PATH_FROM_PARK = Map.of(
            Gear.P, List.of(),
            Gear.R, List.of(Gear.R),
            Gear.N, List.of(Gear.R, Gear.N),
            Gear.D, List.of(Gear.R, Gear.N, Gear.D));

    private double currentSpeedKmh;
    private GearBox gearBox;

    @BeforeEach
    void setUp() {
        currentSpeedKmh = STANDSTILL_KMH;
        gearBox = new GearBox(() -> currentSpeedKmh);
    }

    @ParameterizedTest(name = "{0} -> {1} at {2} km/h")
    @CsvFileSource(resources = "/gearbox/allowed-transitions.csv", numLinesToSkip = 1)
    void changeTo_allowedTransition_switchesToTargetGear(Gear fromGear, Gear targetGear, double speedKmh) {
        shiftFromParkTo(fromGear);
        currentSpeedKmh = speedKmh;

        gearBox.changeTo(targetGear);

        assertEquals(targetGear, gearBox.getCurrentGear());
    }

    @ParameterizedTest(name = "{0} -> {1} at {2} km/h")
    @CsvFileSource(resources = "/gearbox/illegal-transitions.csv", numLinesToSkip = 1)
    void changeTo_illegalTransition_throwsIllegalGearChangeException(Gear fromGear, Gear targetGear,
                                                                      double speedKmh) {
        shiftFromParkTo(fromGear);
        currentSpeedKmh = speedKmh;

        assertThrows(IllegalGearChangeException.class, () -> gearBox.changeTo(targetGear));
    }

    @Test
    void changeTo_illegalTransition_keepsCurrentGear() {
        shiftFromParkTo(Gear.D);
        currentSpeedKmh = CRUISING_SPEED_KMH;

        assertThrows(IllegalGearChangeException.class, () -> gearBox.changeTo(Gear.R));

        assertEquals(Gear.D, gearBox.getCurrentGear());
    }

    @ParameterizedTest
    @EnumSource(Gear.class)
    void changeTo_targetIsCurrentGear_keepsGearWithoutReadingSpeed(Gear currentGear) {
        shiftFromParkTo(currentGear);
        gearBox.setSpeedSensor(GearBoxTest::failingSpeedReading);

        assertDoesNotThrow(() -> gearBox.changeTo(currentGear));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void changeTo_invalidSpeedReading_throwsIllegalArgumentException(double invalidSpeedKmh) {
        currentSpeedKmh = invalidSpeedKmh;

        assertThrows(IllegalArgumentException.class, () -> gearBox.changeTo(Gear.R));
    }

    @Test
    void changeTo_speedSensorFails_propagatesSensorFailure() {
        gearBox.setSpeedSensor(GearBoxTest::failingSpeedReading);

        assertThrows(SensorFailureException.class, () -> gearBox.changeTo(Gear.R));
    }

    @Test
    void changeTo_nullTarget_throwsNullPointerException() {
        assertThrows(NullPointerException.class, () -> gearBox.changeTo(null));
    }

    private void shiftFromParkTo(Gear gear) {
        SHIFT_PATH_FROM_PARK.get(gear).forEach(gearBox::changeTo);
    }

    private static double failingSpeedReading() {
        throw new SensorFailureException("speed sensor unavailable");
    }
}
