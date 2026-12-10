package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.ScholarshipParticipant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScholarshipParticipantTest {

    @Test
    void constructorStoresScholarshipAndInheritedFields() {
        ScholarshipParticipant sp = new ScholarshipParticipant(" S-01 ", 24, 2, false, false, 40, true);

        assertEquals("S-01", sp.getId());
        assertEquals(24, sp.getAge());
        assertEquals(2, sp.getCompletedCourses());
        assertFalse(sp.isBlacklisted());
        assertFalse(sp.hasPassedPlacementTest());
        assertEquals(40, sp.getScholarshipPercent());
        assertTrue(sp.hasPrerequisiteWaiver());
    }

    @Test
    void maximumDiscountUsesHigherOfBaseDiscountAndScholarship() {
        ScholarshipParticipant lowScholarshipReturning =
                new ScholarshipParticipant("S1", 22, 2, false, true, 10, false);
        ScholarshipParticipant highScholarshipNovice =
                new ScholarshipParticipant("S2", 22, 0, false, true, 50, false);
        ScholarshipParticipant equalScholarship =
                new ScholarshipParticipant("S3", 22, 1, false, true, 15, false);

        assertEquals(15, lowScholarshipReturning.getMaximumDiscountPercent());
        assertEquals(50, highScholarshipNovice.getMaximumDiscountPercent());
        assertEquals(15, equalScholarship.getMaximumDiscountPercent());
    }

    @Test
    void prerequisiteWaiverOverridesPlacementTestRequirementForAdvancedCourses() {
        ScholarshipParticipant withWaiver =
                new ScholarshipParticipant("S1", 25, 0, false, false, 20, true);
        ScholarshipParticipant withoutWaiverOrTest =
                new ScholarshipParticipant("S2", 25, 0, false, false, 20, false);
        ScholarshipParticipant withTestNoWaiver =
                new ScholarshipParticipant("S3", 25, 0, false, true, 20, false);

        assertTrue(withWaiver.satisfiesCoursePrerequisite(true));
        assertTrue(withWaiver.satisfiesCoursePrerequisite(false));
        assertFalse(withoutWaiverOrTest.satisfiesCoursePrerequisite(true));
        assertTrue(withoutWaiverOrTest.satisfiesCoursePrerequisite(false));
        assertTrue(withTestNoWaiver.satisfiesCoursePrerequisite(true));
    }
}
