package com.campus.grade.service;

import com.campus.grade.domain.ExamStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 成绩计算规则（全系统唯一口径）：
 * 1. 总评 = 平时×平时权重% + 期中×期中权重% + 期末×期末权重%，四舍五入保留 1 位小数；
 * 2. 总评≥60：绩点 = 总评/10 − 5（5.0 制，最高 5.0）；总评<60：绩点为 0；
 * 3. 等级：A(90-100)、B(80-89.9)、C(70-79.9)、D(60-69.9)、F(<60)；
 * 4. 缺考/违纪：总评与绩点记 0，等级 F；缓考：总评、绩点与等级均为空，待补考后录入；
 * 5. 草稿状态下允许缺少部分成绩，此时总评、绩点与等级为空，提交审核前必须齐全。
 */
public final class GradeCalculator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal SIXTY = new BigDecimal("60");
    private static final BigDecimal TEN = new BigDecimal("10");
    private static final BigDecimal FIVE = new BigDecimal("5");
    private static final BigDecimal ZERO = new BigDecimal("0.0");

    private GradeCalculator() {
    }

    public record GradeResult(
            BigDecimal usualScore,
            BigDecimal midtermScore,
            BigDecimal finalScore,
            BigDecimal totalScore,
            BigDecimal gradePoint,
            String letterGrade,
            ExamStatus examStatus
    ) {
    }

    public static GradeResult calculate(BigDecimal usual, BigDecimal midterm, BigDecimal finalScore,
                                        int usualWeight, int midtermWeight, int finalWeight,
                                        ExamStatus examStatus) {
        if (examStatus == null) {
            throw new IllegalArgumentException("考务状态不能为空");
        }
        if (usualWeight < 0 || midtermWeight < 0 || finalWeight < 0
                || usualWeight + midtermWeight + finalWeight != 100) {
            throw new IllegalArgumentException("成绩权重之和必须为 100");
        }
        if (examStatus == ExamStatus.ABSENT || examStatus == ExamStatus.CHEAT) {
            return new GradeResult(null, null, null, ZERO, ZERO, "F", examStatus);
        }
        if (examStatus == ExamStatus.DEFERRED) {
            return new GradeResult(null, null, null, null, null, null, examStatus);
        }
        BigDecimal normalizedUsual = normalize(usual, "平时成绩");
        BigDecimal normalizedMidterm = normalize(midterm, "期中成绩");
        BigDecimal normalizedFinal = normalize(finalScore, "期末成绩");
        if (normalizedUsual == null || normalizedMidterm == null || normalizedFinal == null) {
            return new GradeResult(normalizedUsual, normalizedMidterm, normalizedFinal, null, null, null, examStatus);
        }
        BigDecimal weighted = normalizedUsual.multiply(BigDecimal.valueOf(usualWeight))
                .add(normalizedMidterm.multiply(BigDecimal.valueOf(midtermWeight)))
                .add(normalizedFinal.multiply(BigDecimal.valueOf(finalWeight)));
        BigDecimal total = weighted.divide(ONE_HUNDRED, 1, RoundingMode.HALF_UP);
        BigDecimal gradePoint = total.compareTo(SIXTY) >= 0
                ? total.divide(TEN, 1, RoundingMode.HALF_UP).subtract(FIVE).setScale(1, RoundingMode.HALF_UP)
                : ZERO;
        return new GradeResult(normalizedUsual, normalizedMidterm, normalizedFinal, total, gradePoint,
                letter(total), examStatus);
    }

    public static String letter(BigDecimal total) {
        if (total.compareTo(new BigDecimal("90")) >= 0) {
            return "A";
        }
        if (total.compareTo(new BigDecimal("80")) >= 0) {
            return "B";
        }
        if (total.compareTo(new BigDecimal("70")) >= 0) {
            return "C";
        }
        if (total.compareTo(SIXTY) >= 0) {
            return "D";
        }
        return "F";
    }

    private static BigDecimal normalize(BigDecimal score, String label) {
        if (score == null) {
            return null;
        }
        if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException(label + "必须在 0 到 100 分之间");
        }
        return score.setScale(1, RoundingMode.HALF_UP);
    }
}
