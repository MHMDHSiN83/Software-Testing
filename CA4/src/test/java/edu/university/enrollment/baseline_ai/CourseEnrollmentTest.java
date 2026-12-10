package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CourseEnrollmentTest {

    // --- Constructor tests ---

    @Test
    void constructorAcceptsValidCapacityAndBasePrice() {
        CourseEnrollment ce = new CourseEnrollment(1, 0, false);
        assertEquals(1, ce.getCapacity());
        assertTrue(ce.getWaitlistSnapshot().isEmpty());
        assertTrue(ce.getAuditLog().isEmpty());
    }

    @Test
    void constructorRejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(0, 1000, false));
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(-5, 1000, false));
    }

    @Test
    void constructorRejectsNegativeBasePrice() {
        assertThrows(IllegalArgumentException.class, () -> new CourseEnrollment(5, -1, false));
    }

    // --- Registration validation tests ---

    @Test
    void registerRejectsNullParticipant() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        assertThrows(NullPointerException.class, () -> ce.register(null, 100));
    }

    @Test
    void registerRejectsBlankId() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("   ", 20, 0, false, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus(""));
        assertEquals(0, ce.getPayableAmount(""));
        assertTrue(ce.getAuditLog().contains("REJECTED::EMPTY_ID"));
    }

    @Test
    void registerValidatesAgeBoundaries() {
        CourseEnrollment ce = new CourseEnrollment(10, 1000, false);

        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("A15", 15, 0, false, false), 100));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("A16", 16, 0, false, false), 100));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("A100", 100, 0, false, false), 100));
        assertEquals(RegistrationResult.REJECTED, ce.register(new Participant("A101", 101, 0, false, false), 100));

        assertTrue(ce.getAuditLog().contains("REJECTED:A15:AGE_OUT_OF_RANGE"));
        assertTrue(ce.getAuditLog().contains("REJECTED:A101:AGE_OUT_OF_RANGE"));
    }

    @Test
    void registerRejectsBlacklistedParticipant() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("B1", 25, 1, true, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus("B1"));
        assertTrue(ce.getAuditLog().contains("REJECTED:B1:BLACKLISTED"));
    }

    @Test
    void registerRejectsNegativeCompletedCourses() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("H1", 25, -1, false, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus("H1"));
        assertTrue(ce.getAuditLog().contains("REJECTED:H1:INVALID_HISTORY"));
    }

    @Test
    void registerChecksPrerequisiteForAdvancedCourse() {
        CourseEnrollment advanced = new CourseEnrollment(5, 1000, true);
        Participant noTest = new Participant("P1", 25, 1, false, false);
        Participant withTest = new Participant("P2", 25, 1, false, true);
        ScholarshipParticipant withWaiver = new ScholarshipParticipant("S1", 25, 0, false, false, 20, true);

        assertEquals(RegistrationResult.REJECTED, advanced.register(noTest, 100));
        assertTrue(advanced.getAuditLog().contains("REJECTED:P1:PREREQUISITE"));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, advanced.register(withTest, 100));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, advanced.register(withWaiver, 100));
    }

    @Test
    void registerValidatesScholarshipPercentRange() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);
        ScholarshipParticipant neg = new ScholarshipParticipant("SNEG", 22, 0, false, true, -1, false);
        ScholarshipParticipant zero = new ScholarshipParticipant("S0", 22, 0, false, true, 0, false);
        ScholarshipParticipant hundred = new ScholarshipParticipant("S100", 22, 0, false, true, 100, false);
        ScholarshipParticipant over = new ScholarshipParticipant("S101", 22, 0, false, true, 101, false);

        assertEquals(RegistrationResult.REJECTED, ce.register(neg, 100));
        assertTrue(ce.getAuditLog().contains("REJECTED:SNEG:INVALID_SCHOLARSHIP"));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(zero, 100));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(hundred, 100));
        assertEquals(RegistrationResult.REJECTED, ce.register(over, 100));
        assertTrue(ce.getAuditLog().contains("REJECTED:S101:INVALID_SCHOLARSHIP"));
    }

    @Test
    void registerReturnsAlreadyProcessedForDuplicateParticipantId() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 25, 0, false, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(p, 100));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(p, 105));
    }

    // --- Pricing & discount calculation tests ---

    @Test
    void calculatePayableAmountRejectsNullParticipant() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        assertThrows(NullPointerException.class, () -> ce.calculatePayableAmount(null));
    }

    @Test
    void calculatePayableAmountAppliesRegularAndLoyaltyDiscounts() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);

        // 0 completed courses -> 5% discount -> 950
        Participant novice = new Participant("P1", 25, 0, false, true);
        assertEquals(950, ce.calculatePayableAmount(novice));

        // completed > 0, placement passed, age <= 30 -> 15% + 10% = 25% -> 750
        Participant loyalYoung = new Participant("P2", 30, 1, false, true);
        assertEquals(750, ce.calculatePayableAmount(loyalYoung));

        // completed > 0, placement passed, age > 30 (regular) -> no loyalty -> 15% -> 850
        Participant olderRegular = new Participant("P3", 31, 2, false, true);
        assertEquals(850, ce.calculatePayableAmount(olderRegular));

        // completed > 0, placement NOT passed, age <= 30 -> no loyalty -> 15% -> 850
        Participant noPlacement = new Participant("P4", 22, 2, false, false);
        assertEquals(850, ce.calculatePayableAmount(noPlacement));
    }

    @Test
    void calculatePayableAmountHandlesScholarshipAndCapping() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, false);

        // Scholarship participant age > 30, completed > 0, placement passed -> eligible for loyalty!
        // max(15, 20) = 20, + 10 loyalty = 30% -> 700
        ScholarshipParticipant olderScholar = new ScholarshipParticipant("S1", 40, 2, false, true, 20, false);
        assertEquals(700, ce.calculatePayableAmount(olderScholar));

        // Scholarship 95% + 10% loyalty -> capped at 100% -> 0
        ScholarshipParticipant highScholar = new ScholarshipParticipant("S2", 25, 1, false, true, 95, false);
        assertEquals(0, ce.calculatePayableAmount(highScholar));

        // Scholarship 60%, no loyalty -> 60% -> 400
        ScholarshipParticipant plainScholar = new ScholarshipParticipant("S3", 25, 0, false, false, 60, false);
        assertEquals(400, ce.calculatePayableAmount(plainScholar));
    }

    // --- Payment, lockout, and unlock workflow tests ---

    @Test
    void paySucceedsFromPendingPaymentAndResetsFailedAttempts() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, false), 100);

        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 101));
        assertEquals(1, ce.getFailedAttempts("P1"));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("P1"));

        assertEquals(PaymentResult.PAID, ce.pay("P1", true, 102));
        assertEquals(Status.ENROLLED, ce.getStatus("P1"));
        assertEquals(0, ce.getFailedAttempts("P1"));
        assertTrue(ce.getAuditLog().contains("PAYMENT_ACCEPTED:P1"));

        // Paying again when already enrolled is NOT_PAYABLE
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("P1", true, 103));
    }

    @Test
    void threeFailedPaymentsLockAccountAndUnlockAfterLockDuration() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, false), 100);

        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 101));
        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 102));
        assertEquals(PaymentResult.LOCKED, ce.pay("P1", false, 103));

        assertEquals(Status.LOCKED, ce.getStatus("P1"));
        assertEquals(3, ce.getFailedAttempts("P1"));
        assertEquals(118, ce.getLockedUntil("P1"));

        // Before unlock time (117 < 118) -> still LOCKED
        assertEquals(PaymentResult.LOCKED, ce.pay("P1", true, 117));
        assertEquals(Status.LOCKED, ce.getStatus("P1"));

        // At exact unlock time (118) -> unlocks and pays
        assertEquals(PaymentResult.PAID, ce.pay("P1", true, 118));
        assertEquals(Status.ENROLLED, ce.getStatus("P1"));
        assertEquals(0, ce.getFailedAttempts("P1"));
        assertTrue(ce.getAuditLog().contains("UNLOCKED:P1"));
    }

    @Test
    void payReturnsNotPayableForUnknownRejectedWaitlistedOrCancelled() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, false), 100);
        ce.register(new Participant("W1", 25, 0, false, false), 101);
        ce.register(new Participant("R1", 10, 0, false, false), 102);

        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("UNKNOWN", true, 105));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("W1", true, 105));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("R1", true, 105));

        ce.cancel("P1");
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("P1", true, 106));
    }

    // --- Waitlist, cancellation, and promotion tests ---

    @Test
    void capacityFullAddsToWaitlistAndRefundPromotesFirstWaitlisted() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, false), 100);
        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("W1", 25, 0, false, false), 101));
        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("W2", 25, 0, false, false), 102));

        assertEquals(List.of("W1", "W2"), ce.getWaitlistSnapshot());
        assertEquals(Status.WAITLISTED, ce.getStatus("W1"));

        // Pay for P1, then cancel P1 -> REFUNDED and promotes W1
        assertEquals(PaymentResult.PAID, ce.pay("P1", true, 103));
        assertEquals(CancelResult.REFUNDED, ce.cancel("P1"));

        assertEquals(Status.CANCELLED, ce.getStatus("P1"));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("W1"));
        assertEquals(Status.WAITLISTED, ce.getStatus("W2"));
        assertEquals(List.of("W2"), ce.getWaitlistSnapshot());
        assertTrue(ce.getAuditLog().contains("REFUNDED:P1"));
        assertTrue(ce.getAuditLog().contains("PROMOTED:W1"));
    }

    @Test
    void cancelPendingOrWaitlistedDoesNotPromoteWaitlist() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, false), 100);
        ce.register(new Participant("W1", 25, 0, false, false), 101);
        ce.register(new Participant("W2", 25, 0, false, false), 102);

        // Cancel waitlisted W1
        assertEquals(CancelResult.CANCELLED, ce.cancel("W1"));
        assertEquals(Status.CANCELLED, ce.getStatus("W1"));
        assertEquals(List.of("W2"), ce.getWaitlistSnapshot());

        // Cancel pending P1 -> CANCELLED, no promotion triggered
        assertEquals(CancelResult.CANCELLED, ce.cancel("P1"));
        assertEquals(Status.CANCELLED, ce.getStatus("P1"));
        assertEquals(Status.WAITLISTED, ce.getStatus("W2"));
    }

    @Test
    void cancelReturnsNotCancellableForUnknownRejectedLockedOrAlreadyCancelled() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("R1", 10, 0, false, false), 100);
        ce.register(new Participant("L1", 25, 0, false, false), 100);
        ce.pay("L1", false, 101);
        ce.pay("L1", false, 102);
        ce.pay("L1", false, 103); // LOCKED

        ce.register(new Participant("C1", 25, 0, false, false), 100);
        assertEquals(CancelResult.CANCELLED, ce.cancel("C1"));

        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("UNKNOWN"));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("R1"));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("L1"));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("C1"));
    }

    // --- Query helpers for unknown participants ---

    @Test
    void queryMethodsHandleUnknownParticipants() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);

        assertNull(ce.getStatus("NO_SUCH"));
        assertEquals(0, ce.getFailedAttempts("NO_SUCH"));
        assertEquals(0, ce.getLockedUntil("NO_SUCH"));
        assertThrows(IllegalArgumentException.class, () -> ce.getPayableAmount("NO_SUCH"));
    }
}
