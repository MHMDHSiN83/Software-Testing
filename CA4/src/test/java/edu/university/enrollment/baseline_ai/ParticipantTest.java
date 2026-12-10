package edu.university.enrollment.baseline_ai;

import edu.university.enrollment.Participant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ParticipantTest {

    @Test
    void constructorTrimsIdAndStoresFields() {
        Participant p = new Participant("  P-101  ", 22, 3, false, true);

        assertEquals("P-101", p.getId());
        assertEquals(22, p.getAge());
        assertEquals(3, p.getCompletedCourses());
        assertFalse(p.isBlacklisted());
        assertTrue(p.hasPassedPlacementTest());
    }

    @Test
    void constructorRejectsNullId() {
        assertThrows(NullPointerException.class,
                () -> new Participant(null, 20, 0, false, false));
    }

    @Test
    void maximumDiscountPercentDependsOnCompletedCourses() {
        Participant novice = new Participant("P1", 20, 0, false, false);
        Participant returning = new Participant("P2", 20, 1, false, false);
        Participant negativeHistory = new Participant("P3", 20, -1, false, false);

        assertEquals(5, novice.getMaximumDiscountPercent());
        assertEquals(15, returning.getMaximumDiscountPercent());
        assertEquals(5, negativeHistory.getMaximumDiscountPercent());
    }

    @Test
    void satisfiesCoursePrerequisiteForRegularAndAdvancedCourses() {
        Participant passed = new Participant("P1", 25, 0, false, true);
        Participant notPassed = new Participant("P2", 25, 0, false, false);

        assertTrue(passed.satisfiesCoursePrerequisite(false));
        assertTrue(passed.satisfiesCoursePrerequisite(true));
        assertTrue(notPassed.satisfiesCoursePrerequisite(false));
        assertFalse(notPassed.satisfiesCoursePrerequisite(true));
    }
}
