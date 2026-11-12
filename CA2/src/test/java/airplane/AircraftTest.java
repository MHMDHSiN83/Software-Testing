package airplane;

import airplane.components.Engine;
import airplane.components.FuelSystem;
import airplane.components.LandingGear;
import airplane.components.NavigationSystem;
import airplane.exceptions.FlightException;
import airplane.models.FlightStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class AircraftTest {

    private static final double FUEL_PER_LEG = 120.0;

    private Engine engine;
    private FuelSystem fuelSystem;
    private LandingGear landingGear;
    private NavigationSystem navigationSystem;
    private Aircraft aircraft;

    @BeforeEach
    void setUp() {
        engine = mock(Engine.class);
        fuelSystem = mock(FuelSystem.class);
        landingGear = mock(LandingGear.class);
        navigationSystem = mock(NavigationSystem.class);
        aircraft = new Aircraft(engine, fuelSystem, landingGear, navigationSystem);
    }

    private void stubHealthyPreflight() {
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(true);
    }

    private void bringToFlight() {
        stubHealthyPreflight();
        aircraft.prepareForTakeoff();
        aircraft.takeOff();
    }

    @Test
    void prepareForTakeoff_allChecksPass_statusIsReady() {
        stubHealthyPreflight();

        aircraft.prepareForTakeoff();

        assertEquals(FlightStatus.READY, aircraft.getStatus());
    }

    @Test
    void prepareForTakeoff_engineNotOperational_throwsAndSkipsRemainingChecks() {
        when(engine.isOperational()).thenReturn(false);

        assertThrows(FlightException.class, () -> aircraft.prepareForTakeoff());

        assertEquals(FlightStatus.GROUNDED, aircraft.getStatus());
        verify(fuelSystem, never()).hasEnoughFuel();
        verifyNoInteractions(navigationSystem);
    }

    @Test
    void prepareForTakeoff_routeUnavailable_throwsFlightException() {
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenReturn(true);
        when(navigationSystem.isRouteAvailable()).thenReturn(false);

        assertThrows(FlightException.class, () -> aircraft.prepareForTakeoff());

        assertEquals(FlightStatus.GROUNDED, aircraft.getStatus());
    }

    @Test
    void prepareForTakeoff_fuelGaugeThrows_exceptionPropagatesUnwrapped() {
        IllegalStateException gaugeError = new IllegalStateException("fuel gauge broken");
        when(engine.isOperational()).thenReturn(true);
        when(fuelSystem.hasEnoughFuel()).thenThrow(gaugeError);

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> aircraft.prepareForTakeoff());

        assertSame(gaugeError, thrown);
        assertEquals(FlightStatus.GROUNDED, aircraft.getStatus());
        verifyNoInteractions(navigationSystem);
    }

    @Test
    void takeOff_ready_startsEngineAndRetractsGear() {
        stubHealthyPreflight();
        doNothing().when(engine).start();
        doNothing().when(landingGear).retract();
        aircraft.prepareForTakeoff();

        aircraft.takeOff();

        assertEquals(FlightStatus.IN_FLIGHT, aircraft.getStatus());
        verify(engine).start();
        verify(landingGear).retract();
    }

    @Test
    void takeOff_engineFailsToStart_abortsWithoutRetractingGear() {
        stubHealthyPreflight();
        IllegalStateException startError = new IllegalStateException("The engine is not operational.");
        doThrow(startError).when(engine).start();
        aircraft.prepareForTakeoff();

        FlightException thrown = assertThrows(FlightException.class, () -> aircraft.takeOff());

        assertSame(startError, thrown.getCause());
        assertEquals(FlightStatus.ABORTED, aircraft.getStatus());
        verify(landingGear, never()).retract();
    }

    @Test
    void takeOff_notPrepared_throwsWithoutTouchingComponents() {
        assertThrows(FlightException.class, () -> aircraft.takeOff());

        verifyNoInteractions(engine, landingGear);
    }

    @Test
    void cruise_engineOperational_consumesFuelOnEveryLeg() {
        bringToFlight();

        aircraft.cruise(FUEL_PER_LEG);
        aircraft.cruise(FUEL_PER_LEG);
        aircraft.cruise(FUEL_PER_LEG);

        assertEquals(FlightStatus.IN_FLIGHT, aircraft.getStatus());
        verify(fuelSystem, times(3)).consumeFuel(FUEL_PER_LEG);
    }

    @Test
    void cruise_engineFailsMidFlight_emergencyLandsWithoutConsumingFuel() {
        bringToFlight();
        when(engine.isOperational()).thenReturn(false);

        aircraft.cruise(FUEL_PER_LEG);

        assertEquals(FlightStatus.LANDED, aircraft.getStatus());
        verify(fuelSystem, never()).consumeFuel(any(Double.class));
        verify(landingGear).deploy();
        verify(engine).stop();
    }

    @Test
    void cruise_fuelRunsOutOnSecondLeg_emergencyLandsAndThrows() {
        bringToFlight();
        IllegalStateException outOfFuel = new IllegalStateException("Not enough fuel.");
        doNothing().doThrow(outOfFuel).when(fuelSystem).consumeFuel(any(Double.class));

        aircraft.cruise(FUEL_PER_LEG);
        FlightException thrown = assertThrows(FlightException.class, () -> aircraft.cruise(FUEL_PER_LEG));

        assertSame(outOfFuel, thrown.getCause());
        assertEquals(FlightStatus.LANDED, aircraft.getStatus());
        verify(fuelSystem, times(2)).consumeFuel(FUEL_PER_LEG);
    }

    @Test
    void cruise_nonPositiveAmount_throwsWithoutConsumingFuel() {
        bringToFlight();

        assertThrows(IllegalArgumentException.class, () -> aircraft.cruise(0));

        verify(fuelSystem, never()).consumeFuel(any(Double.class));
        assertEquals(FlightStatus.IN_FLIGHT, aircraft.getStatus());
    }

    @Test
    void land_inFlight_deploysGearAndStopsEngineOnly() {
        bringToFlight();
        reset(engine, landingGear);

        aircraft.land();

        assertEquals(FlightStatus.LANDED, aircraft.getStatus());
        verify(landingGear, times(1)).deploy();
        verify(engine, times(1)).stop();
        verifyNoMoreInteractions(engine, landingGear);
    }
}
