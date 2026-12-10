package edu.university.enrollment.blackbox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Black-box Equivalence Partitioning (EP) and Boundary Value Analysis (BVA) test suite
 * for CourseEnrollment, Participant, and ScholarshipParticipant.
 */
class BlackBoxEpBvaTest {

    // =========================================================================
    // 1. Constructor EP & BVA: capacity (0, 1, 2) and basePrice (-1, 0, 1)
    // =========================================================================

    @ParameterizedTest(name = "Invalid capacity={0} throws IllegalArgumentException")
    @ValueSource(ints = {-10, -1, 0})
    void constructorRejectsInvalidCapacity(int capacity) {
        assertThrows(IllegalArgumentException.class,
                () -> new CourseEnrollment(capacity, 1000, false));
    }

    @ParameterizedTest(name = "Valid capacity={0} initializes course")
    @ValueSource(ints = {1, 2, 50})
    void constructorAcceptsValidCapacityBoundaries(int capacity) {
        CourseEnrollment ce = new CourseEnrollment(capacity, 1000, false);
        assertEquals(capacity, ce.getCapacity());
    }

    @ParameterizedTest(name = "Invalid basePrice={0} throws IllegalArgumentException")
    @ValueSource(longs = {-100, -1})
    void constructorRejectsNegativeBasePrice(long basePrice) {
        assertThrows(IllegalArgumentException.class,
                () -> new CourseEnrollment(1, basePrice, false));
    }

    @ParameterizedTest(name = "Valid basePrice={0} initializes course")
    @ValueSource(longs = {0, 1, 1000})
    void constructorAcceptsValidBasePriceBoundaries(long basePrice) {
        CourseEnrollment ce = new CourseEnrollment(1, basePrice, false);
        Participant p = new Participant("P1", 25, 0, false, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(p, 100));
        assertTrue(ce.getPayableAmount("P1") >= 0);
    }

    // =========================================================================
    // 2. register() EP & BVA
    // =========================================================================

    @Test
    void registerRejectsNullParticipant() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        assertThrows(NullPointerException.class, () -> ce.register(null, 100));
    }

    @ParameterizedTest(name = "Blank participant id=\"{0}\" is rejected with EMPTY_ID")
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    void registerRejectsBlankIds(String blankId) {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant(blankId, 25, 0, false, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus(""));
        assertEquals(0, ce.getPayableAmount(""));
        assertTrue(ce.getAuditLog().contains("REJECTED::EMPTY_ID"));
    }

    @Test
    void registerReturnsAlreadyProcessedForDuplicateAndTrimmedDuplicateId() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant first = new Participant("P-100", 25, 0, false, true);
        Participant duplicateTrimmed = new Participant("  P-100  ", 30, 2, false, true);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(first, 100));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(duplicateTrimmed, 101));
    }

    @ParameterizedTest(name = "age={0} -> expected={1}")
    @CsvSource({
            "15,  REJECTED",
            "16,  PAYMENT_REQUIRED",
            "17,  PAYMENT_REQUIRED",
            "50,  PAYMENT_REQUIRED",
            "99,  PAYMENT_REQUIRED",
            "100, PAYMENT_REQUIRED",
            "101, REJECTED"
    })
    void registerAgeBoundaryValues(int age, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("AGE-" + age, age, 0, false, true);

        assertEquals(expected, ce.register(p, 100));
        if (expected == RegistrationResult.REJECTED) {
            assertTrue(ce.getAuditLog().contains("REJECTED:AGE-" + age + ":AGE_OUT_OF_RANGE"));
        } else {
            assertEquals(Status.PENDING_PAYMENT, ce.getStatus("AGE-" + age));
        }
    }

    @ParameterizedTest(name = "blacklisted={0} -> expected={1}")
    @CsvSource({
            "false, PAYMENT_REQUIRED",
            "true,  REJECTED"
    })
    void registerBlacklistedPartitions(boolean blacklisted, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("BL-" + blacklisted, 25, 1, blacklisted, true);

        assertEquals(expected, ce.register(p, 100));
        if (blacklisted) {
            assertTrue(ce.getAuditLog().contains("REJECTED:BL-true:BLACKLISTED"));
        }
    }

    @ParameterizedTest(name = "completedCourses={0} -> expected={1}")
    @CsvSource({
            "-1, REJECTED",
            "0,  PAYMENT_REQUIRED",
            "1,  PAYMENT_REQUIRED",
            "5,  PAYMENT_REQUIRED"
    })
    void registerCompletedCoursesBoundaryValues(int completedCourses, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("CC-" + completedCourses, 25, completedCourses, false, true);

        assertEquals(expected, ce.register(p, 100));
        if (expected == RegistrationResult.REJECTED) {
            assertTrue(ce.getAuditLog().contains("REJECTED:CC-" + completedCourses + ":INVALID_HISTORY"));
        }
    }

    @ParameterizedTest(name = "advanced={0}, scholarship={1}, placementPassed={2}, waiver={3} -> {4}")
    @CsvSource({
            "false, false, false, false, PAYMENT_REQUIRED",
            "false, false, true,  false, PAYMENT_REQUIRED",
            "true,  false, false, false, REJECTED",
            "true,  false, true,  false, PAYMENT_REQUIRED",
            "false, true,  false, false, PAYMENT_REQUIRED",
            "false, true,  false, true,  PAYMENT_REQUIRED",
            "true,  true,  false, false, REJECTED",
            "true,  true,  false, true,  PAYMENT_REQUIRED",
            "true,  true,  true,  false, PAYMENT_REQUIRED",
            "true,  true,  true,  true,  PAYMENT_REQUIRED"
    })
    void registerPrerequisitePartitions(boolean advancedCourse,
                                        boolean isScholarship,
                                        boolean placementPassed,
                                        boolean waiver,
                                        RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, advancedCourse);
        Participant p = isScholarship
                ? new ScholarshipParticipant("S1", 25, 0, false, placementPassed, 20, waiver)
                : new Participant("P1", 25, 0, false, placementPassed);

        assertEquals(expected, ce.register(p, 100));
        if (expected == RegistrationResult.REJECTED) {
            assertTrue(ce.getAuditLog().contains("REJECTED:" + p.getId() + ":PREREQUISITE"));
        }
    }

    @ParameterizedTest(name = "scholarshipPercent={0} -> expected={1}")
    @CsvSource({
            "-1,  REJECTED",
            "0,   PAYMENT_REQUIRED",
            "1,   PAYMENT_REQUIRED",
            "50,  PAYMENT_REQUIRED",
            "99,  PAYMENT_REQUIRED",
            "100, PAYMENT_REQUIRED",
            "101, REJECTED"
    })
    void registerScholarshipPercentBoundaryValues(int scholarshipPercent, RegistrationResult expected) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        ScholarshipParticipant sp = new ScholarshipParticipant(
                "SP-" + scholarshipPercent, 25, 0, false, true, scholarshipPercent, false);

        assertEquals(expected, ce.register(sp, 100));
        if (expected == RegistrationResult.REJECTED) {
            assertTrue(ce.getAuditLog().contains("REJECTED:SP-" + scholarshipPercent + ":INVALID_SCHOLARSHIP"));
        }
    }

    @Test
    void registerCapacityBoundariesCapMinusOneCapAndCapPlusOne() {
        int capacity = 2;
        CourseEnrollment ce = new CourseEnrollment(capacity, 1000, false);

        // Active count 0 -> 1 (< cap)
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                ce.register(new Participant("P1", 25, 0, false, true), 100));
        // Active count 1 (cap - 1) -> 2 (exact cap): still gets a seat
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                ce.register(new Participant("P2", 25, 0, false, true), 101));
        // Active count 2 (cap): next registration is waitlisted
        assertEquals(RegistrationResult.WAITLISTED,
                ce.register(new Participant("W1", 25, 0, false, true), 102));
        // Active count still at cap with waitlist non-empty (cap + 1 attempt): waitlisted
        assertEquals(RegistrationResult.WAITLISTED,
                ce.register(new Participant("W2", 25, 0, false, true), 103));

        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("P1"));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("P2"));
        assertEquals(Status.WAITLISTED, ce.getStatus("W1"));
        assertEquals(Status.WAITLISTED, ce.getStatus("W2"));
    }

    // =========================================================================
    // 3. calculatePayableAmount() EP & BVA
    // =========================================================================

    @Test
    void calculatePayableAmountRejectsNullParticipant() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        assertThrows(NullPointerException.class, () -> ce.calculatePayableAmount(null));
    }

    @ParameterizedTest(name = "completedCourses={0} (no placement test) -> payable={1}")
    @CsvSource({
            "0, 950",
            "1, 850"
    })
    void calculatePayableAmountCompletedCoursesBoundaries(int completedCourses, long expectedAmount) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("P1", 25, completedCourses, false, false);

        assertEquals(expectedAmount, ce.calculatePayableAmount(p));
    }

    @ParameterizedTest(name = "Regular participant age={0} -> payable={1}")
    @CsvSource({
            "29, 750",
            "30, 750",
            "31, 850"
    })
    void calculatePayableAmountRegularAgeDependentBoundary(int age, long expectedAmount) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        Participant p = new Participant("REG-" + age, age, 1, false, true);

        assertEquals(expectedAmount, ce.calculatePayableAmount(p));
    }

    @ParameterizedTest(name = "ScholarshipParticipant age={0} (scholarship=20%) -> payable={1}")
    @CsvSource({
            "29, 700",
            "30, 700",
            "31, 700"
    })
    void calculatePayableAmountScholarshipAgeDependentBoundary(int age, long expectedAmount) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        ScholarshipParticipant sp = new ScholarshipParticipant("SCH-" + age, age, 1, false, true, 20, false);

        // Scholarship participants bypass age <= 30 for loyalty: max(15, 20) + 10 = 30% -> 700
        assertEquals(expectedAmount, ce.calculatePayableAmount(sp));
    }

    @ParameterizedTest(name = "scholarshipPercent={0} + 10% loyalty -> payable={1}")
    @CsvSource({
            "89, 10",
            "90, 0",
            "91, 0"
    })
    void calculatePayableAmountTotalDiscountCapBoundaries(int scholarshipPercent, long expectedAmount) {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        ScholarshipParticipant sp = new ScholarshipParticipant(
                "CAP-" + scholarshipPercent, 25, 1, false, true, scholarshipPercent, false);

        assertEquals(expectedAmount, ce.calculatePayableAmount(sp));
    }

    // =========================================================================
    // 4. pay() & cancel() EP & BVA
    // =========================================================================

    @Test
    void payAndCancelHandleNullAndUnknownParticipantId() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);

        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay(null, true, 100));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("UNKNOWN", true, 100));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel(null));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("UNKNOWN"));
    }

    @Test
    void payFailedAttemptsBoundariesOneTwoThree() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);

        // 1st failure -> FAILED
        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 101));
        assertEquals(1, ce.getFailedAttempts("P1"));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("P1"));

        // 2nd failure -> FAILED
        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 102));
        assertEquals(2, ce.getFailedAttempts("P1"));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("P1"));

        // 3rd failure -> LOCKED for 15 minutes
        assertEquals(PaymentResult.LOCKED, ce.pay("P1", false, 103));
        assertEquals(3, ce.getFailedAttempts("P1"));
        assertEquals(Status.LOCKED, ce.getStatus("P1"));
        assertEquals(118, ce.getLockedUntil("P1"));
    }

    @ParameterizedTest(name = "nowOffsetFromLockedUntil={0} -> expectedResult={1}, expectedStatus={2}")
    @CsvSource({
            "-1, LOCKED, LOCKED",
            "0,  PAID,   ENROLLED",
            "1,  PAID,   ENROLLED"
    })
    void payLockoutExpirationTimeBoundaries(long offsetFromLockedUntil,
                                            PaymentResult expectedResult,
                                            Status expectedStatus) {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);
        ce.pay("P1", false, 101);
        ce.pay("P1", false, 102);
        ce.pay("P1", false, 103); // lockedUntil = 118

        long lockedUntil = ce.getLockedUntil("P1");
        assertEquals(118, lockedUntil);

        assertEquals(expectedResult, ce.pay("P1", true, lockedUntil + offsetFromLockedUntil));
        assertEquals(expectedStatus, ce.getStatus("P1"));
    }
}
