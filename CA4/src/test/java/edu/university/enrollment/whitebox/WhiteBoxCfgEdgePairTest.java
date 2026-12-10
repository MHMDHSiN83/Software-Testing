package edu.university.enrollment.whitebox;

import edu.university.enrollment.CourseEnrollment;
import edu.university.enrollment.CourseEnrollment.RegistrationResult;
import edu.university.enrollment.CourseEnrollment.Status;
import edu.university.enrollment.Participant;
import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * White-box CFG and Edge-Pair coverage test suite for CourseEnrollment.validateParticipant
 * (exercised via register).
 *
 * CFG Nodes:
 *   N1  : if (p.getId().isBlank())
 *   N2  : return "EMPTY_ID"
 *   N3  : if (p.getAge() < 16 || p.getAge() > 100)
 *   N4  : return "AGE_OUT_OF_RANGE"
 *   N5  : if (p.isBlacklisted())
 *   N6  : return "BLACKLISTED"
 *   N7  : if (p.getCompletedCourses() < 0)
 *   N8  : return "INVALID_HISTORY"
 *   N9  : if (!p.satisfiesCoursePrerequisite(advancedCourse))
 *   N10 : return "PREREQUISITE"
 *   N11 : if (p instanceof ScholarshipParticipant scholarship)
 *   N12 : if (scholarship.getScholarshipPercent() < 0 || scholarship.getScholarshipPercent() > 100)
 *   N13 : return "INVALID_SCHOLARSHIP"
 *   N14 : return null (valid)
 *
 * Together, Paths 1..8 cover 100% of the 12 feasible Edge-Pairs and all edges/nodes.
 */
class WhiteBoxCfgEdgePairTest {

    /**
     * Path 1: N1 -> N2 (EMPTY_ID)
     * Edge covered: (N1, N2)
     */
    @Test
    void path1_EmptyId_N1_N2() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        Participant p = new Participant("   ", 25, 1, false, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus(""));
        assertTrue(ce.getAuditLog().contains("REJECTED::EMPTY_ID"));
    }

    /**
     * Path 2: N1 -> N3 -> N4 (AGE_OUT_OF_RANGE)
     * Edge-Pair covered: (N1, N3, N4)
     */
    @Test
    void path2_AgeOutOfRange_N1_N3_N4() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        Participant p = new Participant("CFG-P2", 15, 1, false, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus("CFG-P2"));
        assertTrue(ce.getAuditLog().contains("REJECTED:CFG-P2:AGE_OUT_OF_RANGE"));
    }

    /**
     * Path 3: N1 -> N3 -> N5 -> N6 (BLACKLISTED)
     * Edge-Pairs covered: (N1, N3, N5), (N3, N5, N6)
     */
    @Test
    void path3_Blacklisted_N1_N3_N5_N6() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        Participant p = new Participant("CFG-P3", 25, 1, true, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus("CFG-P3"));
        assertTrue(ce.getAuditLog().contains("REJECTED:CFG-P3:BLACKLISTED"));
    }

    /**
     * Path 4: N1 -> N3 -> N5 -> N7 -> N8 (INVALID_HISTORY)
     * Edge-Pairs covered: (N1, N3, N5), (N3, N5, N7), (N5, N7, N8)
     */
    @Test
    void path4_InvalidHistory_N1_N3_N5_N7_N8() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        Participant p = new Participant("CFG-P4", 25, -1, false, true);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus("CFG-P4"));
        assertTrue(ce.getAuditLog().contains("REJECTED:CFG-P4:INVALID_HISTORY"));
    }

    /**
     * Path 5: N1 -> N3 -> N5 -> N7 -> N9 -> N10 (PREREQUISITE)
     * Edge-Pairs covered: (N1, N3, N5), (N3, N5, N7), (N5, N7, N9), (N7, N9, N10)
     */
    @Test
    void path5_PrerequisiteFailed_N1_N3_N5_N7_N9_N10() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        Participant p = new Participant("CFG-P5", 25, 1, false, false);

        assertEquals(RegistrationResult.REJECTED, ce.register(p, 100));
        assertEquals(Status.REJECTED, ce.getStatus("CFG-P5"));
        assertTrue(ce.getAuditLog().contains("REJECTED:CFG-P5:PREREQUISITE"));
    }

    /**
     * Path 6: N1 -> N3 -> N5 -> N7 -> N9 -> N11 -> N14 (Valid Regular Participant)
     * Edge-Pairs covered: (N1, N3, N5), (N3, N5, N7), (N5, N7, N9), (N7, N9, N11), (N9, N11, N14)
     */
    @Test
    void path6_ValidRegularParticipant_N1_N3_N5_N7_N9_N11_N14() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        Participant p = new Participant("CFG-P6", 25, 1, false, true);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(p, 100));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("CFG-P6"));
    }

    /**
     * Path 7: N1 -> N3 -> N5 -> N7 -> N9 -> N11 -> N12 -> N13 (INVALID_SCHOLARSHIP)
     * Edge-Pairs covered: (N1, N3, N5), (N3, N5, N7), (N5, N7, N9), (N7, N9, N11), (N9, N11, N12), (N11, N12, N13)
     */
    @Test
    void path7_InvalidScholarship_N1_N3_N5_N7_N9_N11_N12_N13() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        ScholarshipParticipant sp = new ScholarshipParticipant("CFG-P7", 25, 1, false, true, 105, false);

        assertEquals(RegistrationResult.REJECTED, ce.register(sp, 100));
        assertEquals(Status.REJECTED, ce.getStatus("CFG-P7"));
        assertTrue(ce.getAuditLog().contains("REJECTED:CFG-P7:INVALID_SCHOLARSHIP"));
    }

    /**
     * Path 8: N1 -> N3 -> N5 -> N7 -> N9 -> N11 -> N12 -> N14 (Valid ScholarshipParticipant)
     * Edge-Pairs covered: (N1, N3, N5), (N3, N5, N7), (N5, N7, N9), (N7, N9, N11), (N9, N11, N12), (N11, N12, N14)
     */
    @Test
    void path8_ValidScholarshipParticipant_N1_N3_N5_N7_N9_N11_N12_N14() {
        CourseEnrollment ce = new CourseEnrollment(5, 1000, true);
        ScholarshipParticipant sp = new ScholarshipParticipant("CFG-P8", 25, 1, false, true, 50, false);

        assertEquals(RegistrationResult.PAYMENT_REQUIRED, ce.register(sp, 100));
        assertEquals(Status.PENDING_PAYMENT, ce.getStatus("CFG-P8"));
    }
}
