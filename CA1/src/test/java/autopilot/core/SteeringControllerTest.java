package autopilot.core;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SteeringControllerTest {

    private static final double CITY_SPEED_KMH = 50.0;
    private static final double HIGHWAY_SPEED_KMH = 130.0;
    private static final double MAX_STEP_DEGREES = 60.0;
    private static final double HIGH_SPEED_LIMIT_DEGREES = 90.0;
    // Enough ticks to reach any angle inside the +-450 degree physical range from any other one.
    private static final int TICKS_TO_REACH_ANY_ANGLE = 15;

    private SteeringController steering;

    @BeforeEach
    void setUp() {
        steering = new SteeringController();
    }

    @ParameterizedTest
    @CsvSource({
            "0.0,    0.0",
            "45.0,   45.0",
            "-45.0,  -45.0",
            "60.0,   60.0",
            "-60.0,  -60.0",
            "60.1,   60.0",
            "-60.1,  -60.0",
            "300.0,  60.0",
            "-300.0, -60.0"
    })
    void update_fromCenteredWheel_movesAtMostOneStepTowardRequest(double requestedDegrees,
                                                                 double expectedAngleDegrees) {
        double angle = steering.update(requestedDegrees, CITY_SPEED_KMH);

        assertEquals(expectedAngleDegrees, angle);
    }

    @Test
    void update_requestFartherThanOneStep_reachesRequestOverSeveralTicks() {
        double requestedDegrees = 150.0;

        List<Double> anglesPerTick = List.of(
                steering.update(requestedDegrees, CITY_SPEED_KMH),
                steering.update(requestedDegrees, CITY_SPEED_KMH),
                steering.update(requestedDegrees, CITY_SPEED_KMH));

        assertIterableEquals(List.of(60.0, 120.0, 150.0), anglesPerTick);
    }

    @ParameterizedTest(name = "request {0} deg at {1} km/h -> target {2} deg")
    @CsvSource({
            "500.0,  0.0,   450.0",
            "-500.0, 0.0,   -450.0",
            "450.0,  120.0, 450.0",
            "200.0,  120.0, 200.0",
            "200.0,  120.1, 90.0",
            "-200.0, 120.1, -90.0",
            "90.0,   200.0, 90.0",
            "-45.0,  200.0, -45.0"
    })
    void update_variousSpeeds_clampsTargetToAllowedRange(double requestedDegrees, double speedKmh,
                                                         double expectedTargetDegrees) {
        steering.update(requestedDegrees, speedKmh);

        assertEquals(expectedTargetDegrees, steering.getTargetAngleDegrees());
    }

    @Test
    void update_speedRisesWhileWheelBeyondHighSpeedLimit_steersBackOneStepTowardLimit() {
        double sharpTurnDegrees = 180.0;
        steerTo(sharpTurnDegrees);

        double angle = steering.update(sharpTurnDegrees, HIGHWAY_SPEED_KMH);

        assertEquals(sharpTurnDegrees - MAX_STEP_DEGREES, angle);
    }

    @Test
    void update_speedStaysHighWhileWheelBeyondHighSpeedLimit_settlesAtHighSpeedLimit() {
        double sharpTurnDegrees = 180.0;
        steerTo(sharpTurnDegrees);

        steering.update(sharpTurnDegrees, HIGHWAY_SPEED_KMH);
        double angle = steering.update(sharpTurnDegrees, HIGHWAY_SPEED_KMH);

        assertEquals(HIGH_SPEED_LIMIT_DEGREES, angle);
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void update_nonFiniteRequestedAngle_throwsIllegalArgumentException(double invalidAngleDegrees) {
        assertThrows(IllegalArgumentException.class,
                () -> steering.update(invalidAngleDegrees, CITY_SPEED_KMH));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    void update_invalidSpeed_throwsIllegalArgumentException(double invalidSpeedKmh) {
        assertThrows(IllegalArgumentException.class, () -> steering.update(MAX_STEP_DEGREES, invalidSpeedKmh));
    }

    @Test
    void update_invalidInput_keepsCurrentAngle() {
        double angleBeforeDegrees = 45.0;
        steerTo(angleBeforeDegrees);

        assertThrows(IllegalArgumentException.class, () -> steering.update(Double.NaN, CITY_SPEED_KMH));

        assertEquals(angleBeforeDegrees, steering.getCurrentAngleDegrees());
    }

    @ParameterizedTest(name = "from {0} deg -> {1} deg")
    @CsvSource({
            "0.0,    0.0",
            "45.0,   0.0",
            "-60.0,  0.0",
            "120.0,  60.0",
            "-100.0, -40.0"
    })
    void selfCenter_turnedWheel_movesAtMostOneStepTowardCenter(double initialAngleDegrees,
                                                              double expectedAngleDegrees) {
        steerTo(initialAngleDegrees);

        double angle = steering.selfCenter();

        assertEquals(expectedAngleDegrees, angle);
    }

    @Test
    void selfCenter_afterSteeringRequest_resetsTargetToCenter() {
        steering.update(MAX_STEP_DEGREES * 3, CITY_SPEED_KMH);

        steering.selfCenter();

        assertEquals(0.0, steering.getTargetAngleDegrees());
    }

    private void steerTo(double angleDegrees) {
        for (int tick = 0; tick < TICKS_TO_REACH_ANY_ANGLE; tick++) {
            steering.update(angleDegrees, CITY_SPEED_KMH);
        }
    }
}
