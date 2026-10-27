package autopilot.core;

import autopilot.core.AutoDriver.DriveResult;
import autopilot.core.GearBox.Gear;
import autopilot.exception.SensorFailureException;
import autopilot.sensor.LaneSensor;
import autopilot.sensor.ObstacleSensor;
import autopilot.sensor.SpeedSensor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class AutoDriverTest {

    private static final double CRUISING_SPEED_KMH = 80.0;
    private static final double TARGET_SPEED_KMH = CRUISING_SPEED_KMH;
    private static final double CLEAR_ROAD_DISTANCE_METERS = 100.0;
    private static final double LANE_CENTER_OFFSET_METERS = 0.0;
    private static final double SAFE_MODE_BRAKE_PRESSURE = 30.0;
    private static final double NO_STEERING_DEGREES = 0.0;
    private static final double NO_BRAKE_PRESSURE = 0.0;

    private static final SpeedSensor HEALTHY_SPEED_SENSOR = () -> CRUISING_SPEED_KMH;
    private static final ObstacleSensor HEALTHY_OBSTACLE_SENSOR = () -> CLEAR_ROAD_DISTANCE_METERS;
    private static final LaneSensor HEALTHY_LANE_SENSOR = () -> LANE_CENTER_OFFSET_METERS;

    private static final DriveResult STEADY_CRUISE_RESULT = new DriveResult(
            NO_STEERING_DEGREES, NO_BRAKE_PRESSURE, AdaptiveCruise.Mode.HOLD, false, false);
    private static final DriveResult SAFE_MODE_RESULT = new DriveResult(
            NO_STEERING_DEGREES, SAFE_MODE_BRAKE_PRESSURE, AdaptiveCruise.Mode.BRAKE, false, true);

    @Test
    void tick_healthySensorsOnClearRoadAtTargetSpeed_cruisesWithoutSteeringOrBraking() {
        AutoDriver driver = driverWith(HEALTHY_SPEED_SENSOR, HEALTHY_OBSTACLE_SENSOR, HEALTHY_LANE_SENSOR);

        DriveResult result = driver.tick(Gear.D);

        assertEquals(STEADY_CRUISE_RESULT, result);
    }

    @ParameterizedTest(name = "lane offset {0} m -> steer {1} deg")
    @CsvSource({
            "1.0,  -45.0",
            "-1.0, 45.0"
    })
    void tick_carDriftedFromLaneCenter_steersBackTowardCenter(double laneOffsetMeters,
                                                             double expectedSteeringDegrees) {
        AutoDriver driver = driverWith(HEALTHY_SPEED_SENSOR, HEALTHY_OBSTACLE_SENSOR, () -> laneOffsetMeters);

        DriveResult result = driver.tick(Gear.D);

        assertEquals(expectedSteeringDegrees, result.steeringAngleDegrees());
    }

    static Stream<Arguments> sensorsWithOneFailure() {
        return Stream.of(
                arguments(named("speed sensor fails", (SpeedSensor) AutoDriverTest::failingReading),
                        HEALTHY_OBSTACLE_SENSOR, HEALTHY_LANE_SENSOR),
                arguments(named("obstacle sensor fails", HEALTHY_SPEED_SENSOR),
                        (ObstacleSensor) AutoDriverTest::failingReading, HEALTHY_LANE_SENSOR),
                arguments(named("lane sensor fails", HEALTHY_SPEED_SENSOR),
                        HEALTHY_OBSTACLE_SENSOR, (LaneSensor) AutoDriverTest::failingReading));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("sensorsWithOneFailure")
    void tick_sensorFails_entersSafeModeWithCenteredSteeringAndGentleBraking(SpeedSensor speedSensor,
                                                                             ObstacleSensor obstacleSensor,
                                                                             LaneSensor laneSensor) {
        AutoDriver driver = driverWith(speedSensor, obstacleSensor, laneSensor);

        DriveResult result = driver.tick(Gear.D);

        assertEquals(SAFE_MODE_RESULT, result);
    }

    private static AutoDriver driverWith(SpeedSensor speedSensor, ObstacleSensor obstacleSensor,
                                         LaneSensor laneSensor) {
        return new AutoDriver(speedSensor, obstacleSensor, laneSensor, TARGET_SPEED_KMH);
    }

    private static double failingReading() {
        throw new SensorFailureException("sensor unavailable");
    }
}
