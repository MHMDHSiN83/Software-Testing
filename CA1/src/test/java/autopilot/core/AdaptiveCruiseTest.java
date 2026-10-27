package autopilot.core;

import autopilot.core.AdaptiveCruise.Decision;
import autopilot.core.AdaptiveCruise.Mode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class AdaptiveCruiseTest {

    private static final double TARGET_SPEED_KMH = 100.0;
    // At 80 km/h: safe distance = 40 m, emergency distance = 20 m, release distance = 48 m.
    private static final double SPEED_KMH = 80.0;
    private static final double BRAKING_DISTANCE_METERS = 30.0;
    private static final double EMERGENCY_DISTANCE_METERS = 10.0;
    private static final double RELEASE_DISTANCE_METERS = 48.0;
    private static final double HYSTERESIS_BAND_DISTANCE_METERS = 44.0;
    private static final double OPEN_ROAD_DISTANCE_METERS = 200.0;

    private static final Decision HYSTERESIS_BRAKE = new Decision(Mode.BRAKE, 10.0);
    private static final Decision FULL_ACCELERATION_STEP = new Decision(Mode.ACCELERATE, 5.0);

    private AdaptiveCruise cruise;

    @BeforeEach
    void setUp() {
        cruise = new AdaptiveCruise(TARGET_SPEED_KMH);
    }

    @ParameterizedTest(name = "{0} km/h -> {1} m")
    @CsvSource({
            "0.0,   0.0",
            "1.0,   0.5",
            "80.0,  40.0",
            "130.0, 65.0"
    })
    void safeDistanceFor_validSpeed_returnsHalfOfSpeedInMeters(double speedKmh, double expectedDistanceMeters) {
        assertEquals(expectedDistanceMeters, cruise.safeDistanceFor(speedKmh));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void safeDistanceFor_invalidSpeed_throwsIllegalArgumentException(double invalidSpeedKmh) {
        assertThrows(IllegalArgumentException.class, () -> cruise.safeDistanceFor(invalidSpeedKmh));
    }

    static Stream<Arguments> decisionsWithoutPreviousBraking() {
        return Stream.of(
                arguments(80.0, 0.0, new Decision(Mode.EMERGENCY_BRAKE, 100.0)),
                arguments(80.0, 20.0, new Decision(Mode.EMERGENCY_BRAKE, 100.0)),
                arguments(80.0, 30.0, new Decision(Mode.BRAKE, 25.0)),
                arguments(80.0, 35.0, new Decision(Mode.BRAKE, 12.5)),
                arguments(80.0, 40.0, new Decision(Mode.HOLD, 0.0)),
                arguments(80.0, 44.0, new Decision(Mode.ACCELERATE, 5.0)),
                arguments(98.0, 200.0, new Decision(Mode.ACCELERATE, 2.0)),
                arguments(100.0, 200.0, new Decision(Mode.HOLD, 0.0)),
                arguments(110.0, 200.0, new Decision(Mode.HOLD, 0.0)),
                arguments(0.0, 0.0, new Decision(Mode.EMERGENCY_BRAKE, 100.0)),
                arguments(0.0, 10.0, new Decision(Mode.ACCELERATE, 5.0)));
    }

    @ParameterizedTest(name = "{0} km/h, {1} m -> {2}")
    @MethodSource("decisionsWithoutPreviousBraking")
    void update_notBrakingBefore_decidesByDistanceAndSpeed(double speedKmh, double distanceMeters,
                                                           Decision expectedDecision) {
        Decision decision = cruise.update(speedKmh, distanceMeters);

        assertEquals(expectedDecision, decision);
    }

    @ParameterizedTest(name = "{0} m -> {1} {2}")
    @CsvSource({
            "15.0,  EMERGENCY_BRAKE, 100.0",
            "30.0,  BRAKE,           25.0",
            "40.0,  BRAKE,           10.0",
            "44.0,  BRAKE,           10.0",
            "47.9,  BRAKE,           10.0",
            "48.0,  ACCELERATE,      5.0",
            "200.0, ACCELERATE,      5.0"
    })
    void update_afterBraking_appliesHysteresisUntilReleaseDistance(double distanceMeters, Mode expectedMode,
                                                                  double expectedAmount) {
        cruise.update(SPEED_KMH, BRAKING_DISTANCE_METERS);

        Decision decision = cruise.update(SPEED_KMH, distanceMeters);

        assertEquals(new Decision(expectedMode, expectedAmount), decision);
    }

    @Test
    void update_afterEmergencyBrake_keepsBrakingInsideHysteresisBand() {
        cruise.update(SPEED_KMH, EMERGENCY_DISTANCE_METERS);

        Decision decision = cruise.update(SPEED_KMH, HYSTERESIS_BAND_DISTANCE_METERS);

        assertEquals(HYSTERESIS_BRAKE, decision);
    }

    @Test
    void update_afterBrakingWasReleased_acceleratesInsideHysteresisBand() {
        cruise.update(SPEED_KMH, BRAKING_DISTANCE_METERS);
        cruise.update(SPEED_KMH, RELEASE_DISTANCE_METERS);

        Decision decision = cruise.update(SPEED_KMH, HYSTERESIS_BAND_DISTANCE_METERS);

        assertEquals(FULL_ACCELERATION_STEP, decision);
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void update_invalidSpeed_throwsIllegalArgumentException(double invalidSpeedKmh) {
        assertThrows(IllegalArgumentException.class,
                () -> cruise.update(invalidSpeedKmh, OPEN_ROAD_DISTANCE_METERS));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void update_invalidDistance_throwsIllegalArgumentException(double invalidDistanceMeters) {
        assertThrows(IllegalArgumentException.class, () -> cruise.update(SPEED_KMH, invalidDistanceMeters));
    }
}
