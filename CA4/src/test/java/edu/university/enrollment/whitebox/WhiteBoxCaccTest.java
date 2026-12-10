package edu.university.enrollment.whitebox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * White-box Correlated Active Clause Coverage (CACC) test suite for the loyalty discount
 * predicate in CourseEnrollment.calculatePayableAmount:
 *
 *   P = A && B && (C || D)
 *
 * where:
 *   A : completedCourses > 0
 *   B : hasPassedPlacementTest()
 *   C : age <= 30
 *   D : participant instanceof ScholarshipParticipant
 *
 * CACC Pairs (basePrice = 1000):
 *   Major Clause A : (T1: T,T,T,F -> P=T) vs (T2: F,T,T,F -> P=F)
 *   Major Clause B : (T1: T,T,T,F -> P=T) vs (T3: T,F,T,F -> P=F)
 *   Major Clause C : (T1: T,T,T,F -> P=T) vs (T4: T,T,F,F -> P=F)
 *   Major Clause D : (T5: T,T,F,T -> P=T) vs (T4: T,T,F,F -> P=F)
 */
class WhiteBoxCaccTest {

    private static final long BASE_PRICE = 1000L;

    /**
     * T1 (A=T, B=T, C=T, D=F -> P=T):
     * True half of CACC pairs for Major Clauses A, B, and C.
     * Regular participant: base 15% + 10% loyalty = 25% discount -> payable 750.
     */
    @Test
    void cacc_T1_TrueBaseForClausesABC_LoyaltyApplied() {
        CourseEnrollment ce = new CourseEnrollment(5, BASE_PRICE, false);
        Participant p = new Participant("CACC-T1", 25, 2, false, true);

        assertEquals(750L, ce.calculatePayableAmount(p));
    }

    /**
     * T2 (A=F, B=T, C=T, D=F -> P=F):
     * Major Clause A = false (paired with T1 where A = true).
     * Regular participant with 0 completed courses: base 5%, no loyalty -> payable 950.
     */
    @Test
    void cacc_T2_MajorClauseA_False_NoLoyaltyDiscount() {
        CourseEnrollment ce = new CourseEnrollment(5, BASE_PRICE, false);
        Participant p = new Participant("CACC-T2", 25, 0, false, true);

        assertEquals(950L, ce.calculatePayableAmount(p));
    }

    /**
     * T3 (A=T, B=F, C=T, D=F -> P=F):
     * Major Clause B = false (paired with T1 where B = true).
     * Regular participant without placement test: base 15%, no loyalty -> payable 850.
     */
    @Test
    void cacc_T3_MajorClauseB_False_NoLoyaltyDiscount() {
        CourseEnrollment ce = new CourseEnrollment(5, BASE_PRICE, false);
        Participant p = new Participant("CACC-T3", 25, 2, false, false);

        assertEquals(850L, ce.calculatePayableAmount(p));
    }

    /**
     * T4 (A=T, B=T, C=F, D=F -> P=F):
     * Major Clause C = false (paired with T1 where C = true)
     * AND Major Clause D = false (paired with T5 where D = true).
     * Regular participant age > 30: base 15%, no loyalty -> payable 850.
     */
    @Test
    void cacc_T4_MajorClauseCD_False_NoLoyaltyDiscount() {
        CourseEnrollment ce = new CourseEnrollment(5, BASE_PRICE, false);
        Participant p = new Participant("CACC-T4", 35, 2, false, true);

        assertEquals(850L, ce.calculatePayableAmount(p));
    }

    /**
     * T5 (A=T, B=T, C=F, D=T -> P=T):
     * Major Clause D = true (paired with T4 where D = false).
     * ScholarshipParticipant age > 30 with scholarshipPercent=10 (< 15% base):
     * base max(15, 10) = 15% + 10% loyalty = 25% discount -> payable 750.
     */
    @Test
    void cacc_T5_MajorClauseD_True_ScholarshipGrantsLoyaltyDiscount() {
        CourseEnrollment ce = new CourseEnrollment(5, BASE_PRICE, false);
        ScholarshipParticipant sp = new ScholarshipParticipant("CACC-T5", 35, 2, false, true, 10, false);

        assertEquals(750L, ce.calculatePayableAmount(sp));
    }
}
