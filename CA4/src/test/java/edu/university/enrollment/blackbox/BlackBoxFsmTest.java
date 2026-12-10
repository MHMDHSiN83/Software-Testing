package edu.university.enrollment.blackbox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Black-box Finite State Machine (FSM) test suite covering 100% of legal transitions,
 * all illegal transitions, duplicate registration guards, and critical transition pairs.
 */
class BlackBoxFsmTest {

    // =========================================================================
    // 1. Legal Transitions from NEW
    // =========================================================================

    @Test
    void legalTransition_NewToRejected() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant invalid = new Participant("R1", 10, 0, false, false);

        assertNull(ce.getStatus("R1"));
        assertEquals(RegistrationResult.REJECTED, ce.register(invalid, 100));
        assertEquals(Status.REJECTED, ce.getStatus("R1"));
    }

    @Test
    void legalTransition_NewToPendingPayment() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant valid = new Participant("P1", 25, 0, false, true);

        assertNull(ce.getStatus("P1"));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(valid, 100));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("P1"));
    }

    @Test
    void legalTransition_NewToWaitlisted() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);

        Participant waitlisted = new Participant("W1", 25, 0, false, true);
        assertEquals(RegistrationResult.WAITLISTED, ce.register(waitlisted, 101));
        assertEquals(Status.WAITLISTED, ce.getStatus("W1"));
        assertEquals(List.of("W1"), ce.getWaitlistSnapshot());
    }

    // =========================================================================
    // 2. Legal Transitions from PENDING_PAYMENT, LOCKED, WAITLISTED, ENROLLED
    // =========================================================================

    @Test
    void legalTransitions_PendingPaymentFailedAndPaid() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);

        // PENDING_PAYMENT -> PENDING_PAYMENT on failed payment (< 3)
        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 101));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("P1"));
        assertEquals(1, ce.getFailedAttempts("P1"));

        // PENDING_PAYMENT -> ENROLLED on accepted payment
        assertEquals(PaymentResult.PAID, ce.pay("P1", true, 102));
        assertEquals(Status.ENROLLED, ce.getStatus("P1"));
        assertEquals(0, ce.getFailedAttempts("P1"));
    }

    @Test
    void legalTransitions_LockedStaysLockedBeforeExpiryAndUnlocksToEnrolled() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);

        // PENDING_PAYMENT -> LOCKED on 3rd failed payment
        ce.pay("P1", false, 101);
        ce.pay("P1", false, 102);
        assertEquals(PaymentResult.LOCKED, ce.pay("P1", false, 103));
        assertEquals(Status.LOCKED, ce.getStatus("P1"));
        assertEquals(118, ce.getLockedUntil("P1"));

        // LOCKED -> LOCKED while now < lockedUntil
        assertEquals(PaymentResult.LOCKED, ce.pay("P1", true, 110));
        assertEquals(Status.LOCKED, ce.getStatus("P1"));

        // LOCKED -> ENROLLED when now >= lockedUntil and payment accepted
        assertEquals(PaymentResult.PAID, ce.pay("P1", true, 118));
        assertEquals(Status.ENROLLED, ce.getStatus("P1"));
        assertEquals(0, ce.getFailedAttempts("P1"));
        assertTrue(ce.getAuditLog().contains("UNLOCKED:P1"));
    }

    @Test
    void legalTransition_WaitlistedToCancelled() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);
        ce.register(new Participant("W1", 25, 0, false, true), 101);

        assertEquals(CancelResult.CANCELLED, ce.cancel("W1"));
        assertEquals(Status.CANCELLED, ce.getStatus("W1"));
        assertTrue(ce.getWaitlistSnapshot().isEmpty());
        assertTrue(ce.getAuditLog().contains("CANCELLED:W1"));
    }

    @Test
    void duplicateRegistrationInEveryExistingStateReturnsAlreadyProcessed() {
        CourseEnrollment ce = new CourseEnrollment(3, 1000, false);

        Participant rejected = new Participant("R1", 10, 0, false, false);
        Participant pending = new Participant("P1", 25, 0, false, true);
        Participant enrolled = new Participant("E1", 25, 0, false, true);
        Participant locked = new Participant("L1", 25, 0, false, true);
        Participant waitlisted = new Participant("W1", 25, 0, false, true);

        ce.register(rejected, 100);
        ce.register(pending, 100);
        ce.register(enrolled, 100);
        ce.pay("E1", true, 101);
        ce.register(locked, 100);
        ce.pay("L1", false, 101);
        ce.pay("L1", false, 102);
        ce.pay("L1", false, 103);
        ce.register(waitlisted, 104); // capacity 3 filled by P1, E1, L1

        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(rejected, 200));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(pending, 200));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(enrolled, 200));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(locked, 200));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(waitlisted, 200));

        // Cancelled participant also cannot re-register
        ce.cancel("P1");
        assertEquals(Status.CANCELLED, ce.getStatus("P1"));
        assertEquals(RegistrationResult.ALREADY_PROCESSED, ce.register(pending, 201));
    }

    // =========================================================================
    // 3. All Illegal Transitions for pay() and cancel()
    // =========================================================================

    @Test
    void illegalPayTransitions_NewRejectedWaitlistedEnrolledCancelled() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);

        // NEW (unregistered)
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("NEW_ID", true, 100));
        assertNull(ce.getStatus("NEW_ID"));

        // REJECTED
        ce.register(new Participant("R1", 10, 0, false, false), 100);
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("R1", true, 101));
        assertEquals(Status.REJECTED, ce.getStatus("R1"));

        // ENROLLED
        ce.register(new Participant("E1", 25, 0, false, true), 100);
        assertEquals(PaymentResult.PAID, ce.pay("E1", true, 101));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("E1", true, 102));
        assertEquals(Status.ENROLLED, ce.getStatus("E1"));

        // Fill 2nd seat and add WAITLISTED
        ce.register(new Participant("P2", 25, 0, false, true), 100);
        ce.register(new Participant("W1", 25, 0, false, true), 101);
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("W1", true, 102));
        assertEquals(Status.WAITLISTED, ce.getStatus("W1"));

        // CANCELLED
        ce.cancel("P2");
        assertEquals(Status.CANCELLED, ce.getStatus("P2"));
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("P2", true, 103));
        assertEquals(Status.CANCELLED, ce.getStatus("P2"));
    }

    @Test
    void illegalCancelTransitions_NewRejectedLockedCancelled() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);

        // NEW (unregistered)
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("NEW_ID"));
        assertNull(ce.getStatus("NEW_ID"));

        // REJECTED
        ce.register(new Participant("R1", 10, 0, false, false), 100);
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("R1"));
        assertEquals(Status.REJECTED, ce.getStatus("R1"));

        // LOCKED
        ce.register(new Participant("L1", 25, 0, false, true), 100);
        ce.pay("L1", false, 101);
        ce.pay("L1", false, 102);
        ce.pay("L1", false, 103);
        assertEquals(Status.LOCKED, ce.getStatus("L1"));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("L1"));
        assertEquals(Status.LOCKED, ce.getStatus("L1"));

        // CANCELLED (already cancelled)
        ce.register(new Participant("C1", 25, 0, false, true), 100);
        assertEquals(CancelResult.CANCELLED, ce.cancel("C1"));
        assertEquals(CancelResult.NOT_CANCELLABLE, ce.cancel("C1"));
        assertEquals(Status.CANCELLED, ce.getStatus("C1"));
    }

    // =========================================================================
    // 4. Critical Transition Pairs
    // =========================================================================

    /**
     * Critical Transition Pair 1:
     * 3rd failed pay -> LOCKED -> pay(false) at t >= lockedUntil -> unlocks and immediately
     * re-locks because failedAttempts is not reset on unlock.
     */
    @Test
    void transitionPair_LockUnlockAndImmediateRelockOnFailure() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);

        // Transition 1: PENDING_PAYMENT -> LOCKED on 3rd failure at t=103 (lockedUntil = 118)
        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 101));
        assertEquals(PaymentResult.FAILED, ce.pay("P1", false, 102));
        assertEquals(PaymentResult.LOCKED, ce.pay("P1", false, 103));
        assertEquals(Status.LOCKED, ce.getStatus("P1"));
        assertEquals(3, ce.getFailedAttempts("P1"));
        assertEquals(118, ce.getLockedUntil("P1"));

        // Transition 2: LOCKED -> (unlocks at t=118) -> pay(false) immediately re-locks (failedAttempts=4, lockedUntil=133)
        assertEquals(PaymentResult.LOCKED, ce.pay("P1", false, 118));
        assertEquals(Status.LOCKED, ce.getStatus("P1"));
        assertEquals(4, ce.getFailedAttempts("P1"));
        assertEquals(133, ce.getLockedUntil("P1"));
        assertTrue(ce.getAuditLog().contains("UNLOCKED:P1"));
        assertTrue(ce.getAuditLog().contains("PAYMENT_FAILED:P1:4"));
        assertTrue(ce.getAuditLog().contains("LOCKED:P1:133"));
    }

    /**
     * Critical Transition Pair 2:
     * ENROLLED -> cancel/REFUNDED -> promotes first WAITLISTED to PENDING_PAYMENT
     * -> promoted participant pays -> ENROLLED.
     */
    @Test
    void transitionPair_RefundPromotesWaitlistAndPromotedPays() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("E1", 25, 0, false, true), 100);
        assertEquals(PaymentResult.PAID, ce.pay("E1", true, 101));

        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("W1", 25, 0, false, true), 102));
        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("W2", 25, 0, false, true), 103));
        assertEquals(List.of("W1", "W2"), ce.getWaitlistSnapshot());

        // Transition 1: ENROLLED -> CANCELLED (REFUNDED) triggers promotion of W1 -> PENDING_PAYMENT
        assertEquals(CancelResult.REFUNDED, ce.cancel("E1"));
        assertEquals(Status.CANCELLED, ce.getStatus("E1"));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("W1"));
        assertEquals(Status.WAITLISTED, ce.getStatus("W2"));
        assertEquals(List.of("W2"), ce.getWaitlistSnapshot());
        assertTrue(ce.getAuditLog().contains("REFUNDED:E1"));
        assertTrue(ce.getAuditLog().contains("PROMOTED:W1"));

        // Transition 2: Promoted W1 pays -> ENROLLED
        assertEquals(PaymentResult.PAID, ce.pay("W1", true, 104));
        assertEquals(Status.ENROLLED, ce.getStatus("W1"));
        assertTrue(ce.getAuditLog().contains("PAYMENT_ACCEPTED:W1"));
    }

    /**
     * Critical Transition Pair 3:
     * PENDING_PAYMENT -> cancel/CANCELLED -> verify waitlist is NOT promoted
     * and subsequent pay returns NOT_PAYABLE.
     */
    @Test
    void transitionPair_CancelPendingDoesNotPromoteAndBlocksPayment() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(new Participant("P1", 25, 0, false, true), 100));
        assertEquals(RegistrationResult.WAITLISTED, ce.register(new Participant("W1", 25, 0, false, true), 101));

        // Transition 1: PENDING_PAYMENT -> CANCELLED (does NOT promote W1)
        assertEquals(CancelResult.CANCELLED, ce.cancel("P1"));
        assertEquals(Status.CANCELLED, ce.getStatus("P1"));
        assertEquals(Status.WAITLISTED, ce.getStatus("W1"));
        assertEquals(List.of("W1"), ce.getWaitlistSnapshot());
        assertFalse(ce.getAuditLog().contains("PROMOTED:W1"));

        // Transition 2: Subsequent pay on cancelled P1 returns NOT_PAYABLE
        assertEquals(PaymentResult.NOT_PAYABLE, ce.pay("P1", true, 102));
        assertEquals(Status.CANCELLED, ce.getStatus("P1"));
    }
}
