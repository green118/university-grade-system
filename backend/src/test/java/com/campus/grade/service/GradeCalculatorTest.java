package com.campus.grade.service;

import com.campus.grade.domain.ExamStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GradeCalculatorTest {

    private GradeCalculator.GradeResult calculate(String usual, String midterm, String finalScore, ExamStatus status) {
        return GradeCalculator.calculate(new BigDecimal(usual), new BigDecimal(midterm), new BigDecimal(finalScore),
                20, 20, 60, status);
    }

    @Test
    void calculatesWeightedTotalAndFivePointGpa() {
        GradeCalculator.GradeResult result = calculate("80", "75", "90", ExamStatus.NORMAL);
        assertEquals(new BigDecimal("85.0"), result.totalScore());
        assertEquals(new BigDecimal("3.5"), result.gradePoint());
        assertEquals("B", result.letterGrade());
    }

    @Test
    void roundsWeightedResultHalfUpToOneDecimal() {
        GradeCalculator.GradeResult result = calculate("89", "90", "88", ExamStatus.NORMAL);
        assertEquals(new BigDecimal("88.6"), result.totalScore());
        assertEquals(new BigDecimal("3.9"), result.gradePoint());
        assertEquals("B", result.letterGrade());
    }

    @Test
    void failedCourseGetsZeroGradePointAndF() {
        GradeCalculator.GradeResult result = calculate("50", "55", "45", ExamStatus.NORMAL);
        assertEquals(new BigDecimal("48.0"), result.totalScore());
        assertEquals(new BigDecimal("0.0"), result.gradePoint());
        assertEquals("F", result.letterGrade());
    }

    @Test
    void scoreBoundarySixtyIsPassed() {
        GradeCalculator.GradeResult result = GradeCalculator.calculate(
                new BigDecimal("60"), new BigDecimal("60"), new BigDecimal("60"), 20, 20, 60, ExamStatus.NORMAL);
        assertEquals(new BigDecimal("60.0"), result.totalScore());
        assertEquals(new BigDecimal("1.0"), result.gradePoint());
        assertEquals("D", result.letterGrade());
    }

    @Test
    void absentAndCheatingAreZeroWithF() {
        for (ExamStatus status : new ExamStatus[]{ExamStatus.ABSENT, ExamStatus.CHEAT}) {
            GradeCalculator.GradeResult result = calculate("80", "80", "80", status);
            assertNull(result.usualScore());
            assertNull(result.midtermScore());
            assertNull(result.finalScore());
            assertEquals(new BigDecimal("0.0"), result.totalScore());
            assertEquals(new BigDecimal("0.0"), result.gradePoint());
            assertEquals("F", result.letterGrade());
        }
    }

    @Test
    void deferredKeepsResultEmpty() {
        GradeCalculator.GradeResult result = calculate("80", "80", "80", ExamStatus.DEFERRED);
        assertNull(result.usualScore());
        assertNull(result.totalScore());
        assertNull(result.gradePoint());
        assertNull(result.letterGrade());
    }

    @Test
    void partialDraftScoresDoNotProduceTotalYet() {
        GradeCalculator.GradeResult result = GradeCalculator.calculate(
                new BigDecimal("88"), null, new BigDecimal("90"), 20, 20, 60, ExamStatus.NORMAL);
        assertEquals(new BigDecimal("88.0"), result.usualScore());
        assertNull(result.totalScore());
        assertNull(result.gradePoint());
        assertNull(result.letterGrade());
    }

    @Test
    void rejectsScoreOutsideRange() {
        assertThrows(IllegalArgumentException.class, () -> calculate("101", "80", "80", ExamStatus.NORMAL));
        assertThrows(IllegalArgumentException.class, () -> calculate("-1", "80", "80", ExamStatus.NORMAL));
    }

    @Test
    void rejectsInvalidWeightSum() {
        assertThrows(IllegalArgumentException.class, () -> GradeCalculator.calculate(
                new BigDecimal("80"), new BigDecimal("80"), new BigDecimal("80"), 20, 20, 50, ExamStatus.NORMAL));
    }
}
