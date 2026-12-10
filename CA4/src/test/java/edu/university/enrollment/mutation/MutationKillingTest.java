package edu.university.enrollment.mutation;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.CancelResult;
import edu.university.enrollment.CourseEnrollment.PaymentResult;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Targeted mutation-killing test suite addressing the 10 killable surviving mutants
 * remaining after baseline_ai, blackbox, and whitebox test suites.
 */
class MutationKillingTest {

    /**
     * Kills CourseEnrollment line 67 (VoidMethodCallMutator):
     * removed call to audit("WAITLISTED:" + participant.getId()).
     */
    @Test
    void killLine67_registerWaitlistedAuditLog() {
        CourseEnrollment ce = new CourseEnrollment(1, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);
        assertEquals(RegistrationResult.WAITLISTED,
                ce.register(new Participant("W1", 25, 0, false, true), 101));

        assertTrue(ce.getAuditLog().contains("WAITLISTED:W1"));
    }

    /**
     * Kills CourseEnrollment line 72 (VoidMethodCallMutator):
     * removed call to audit("PAYMENT_REQUIRED:" + id + ":" + amount + ":" + nowEpochMinute).
     */
    @Test
    void killLine72_registerPaymentRequiredAuditLog() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 25, 0, false, false); // 5% discount -> 950

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(p, 500));
        assertTrue(ce.getAuditLog().contains("PAYMENT_REQUIRED:P1:950:500"));
    }

    /**
     * Kills CourseEnrollment line 109 (RemoveConditionalMutator_EQUAL_IF):
     * if (record.status == Status.LOCKED) replaced with true would emit "UNLOCKED:<id>"
     * when paying a PENDING_PAYMENT participant.
     */
    @Test
    void killLine109_payPendingDoesNotEmitUnlockedAudit() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);

        assertEquals(PaymentResult.PAID, ce.pay("P1", true, 101));
        assertEquals(Status.ENROLLED, ce.getStatus("P1"));
        assertFalse(ce.getAuditLog().contains("UNLOCKED:P1"));
    }

    /**
     * Kills CourseEnrollment line 144 (RemoveConditionalMutator_EQUAL_IF):
     * while (!waitlist.isEmpty()) replaced with true throws NoSuchElementException
     * on waitlist.removeFirst() when cancelling an ENROLLED participant with an empty waitlist.
     */
    @Test
    void killLine144_cancelEnrolledWithEmptyWaitlist() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        ce.register(new Participant("P1", 25, 0, false, true), 100);
        assertEquals(PaymentResult.PAID, ce.pay("P1", true, 101));

        assertEquals(CancelResult.REFUNDED, ce.cancel("P1"));
        assertEquals(Status.CANCELLED, ce.getStatus("P1"));
        assertTrue(ce.getWaitlistSnapshot().isEmpty());
    }

    /**
     * Kills all 4 remaining CourseEnrollment line 158 mutants in activeEnrollmentCount():
     * - 3x RemoveConditionalMutator_EQUAL_ELSE (PENDING_PAYMENT, ENROLLED, LOCKED must each count)
     * - 1x RemoveConditionalMutator_EQUAL_IF (CANCELLED must NOT count as active)
     */
    @Test
    void killLine158_activeCountIncludesPendingEnrolledLockedAndExcludesCancelled() {
        // 1. PENDING_PAYMENT occupies the single seat -> 2nd registrant is WAITLISTED
        CourseEnrollment pendingCase = new CourseEnrollment(1, 1000, false);
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                pendingCase.register(new Participant("P1", 25, 0, false, true), 100));
        assertEquals(RegistrationResult.WAITLISTED,
                pendingCase.register(new Participant("P2", 25, 0, false, true), 101));

        // 2. ENROLLED occupies the single seat -> 2nd registrant is WAITLISTED
        CourseEnrollment enrolledCase = new CourseEnrollment(1, 1000, false);
        enrolledCase.register(new Participant("E1", 25, 0, false, true), 100);
        assertEquals(PaymentResult.PAID, enrolledCase.pay("E1", true, 101));
        assertEquals(RegistrationResult.WAITLISTED,
                enrolledCase.register(new Participant("E2", 25, 0, false, true), 102));

        // 3. LOCKED occupies the single seat -> 2nd registrant is WAITLISTED
        CourseEnrollment lockedCase = new CourseEnrollment(1, 1000, false);
        lockedCase.register(new Participant("L1", 25, 0, false, true), 100);
        lockedCase.pay("L1", false, 101);
        lockedCase.pay("L1", false, 102);
        assertEquals(PaymentResult.LOCKED, lockedCase.pay("L1", false, 103));
        assertEquals(Status.LOCKED, lockedCase.getStatus("L1"));
        assertEquals(RegistrationResult.WAITLISTED,
                lockedCase.register(new Participant("L2", 25, 0, false, true), 104));

        // 4. CANCELLED frees the seat -> 2nd registrant gets PAYMENT_REQUIRED (not WAITLISTED)
        CourseEnrollment cancelledCase = new CourseEnrollment(1, 1000, false);
        cancelledCase.register(new Participant("C1", 25, 0, false, true), 100);
        assertEquals(CancelResult.CANCELLED, cancelledCase.cancel("C1"));
        assertEquals(Status.CANCELLED, cancelledCase.getStatus("C1"));
        assertEquals(RegistrationResult.PAYMENT_REQUIRED,
                cancelledCase.register(new Participant("C2", 25, 0, false, true), 101));
    }

    /**
     * Kills CourseEnrollment line 174 (PrimitiveReturnsMutator):
     * replaced long return with 0 for getPayableAmount().
     */
    @Test
    void killLine174_getPayableAmountReturnsNonZero() {
        CourseEnrollment ce = new CourseEnrollment(2, 1000, false);
        Participant p = new Participant("P1", 25, 0, false, false); // 5% discount -> 950

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(p, 100));
        assertEquals(950L, ce.getPayableAmount("P1"));
    }

    /**
     * Kills ScholarshipParticipant line 17 (BooleanTrueReturnValsMutator):
     * replaced boolean return with true for hasPrerequisiteWaiver().
     */
    @Test
    void killScholarshipLine17_hasPrerequisiteWaiverFalse() {
        ScholarshipParticipant sp = new ScholarshipParticipant("S1", 25, 0, false, false, 30, false);

        assertFalse(sp.hasPrerequisiteWaiver());
    }
}
