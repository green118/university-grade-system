package com.campus.grade.dto;

import java.math.BigDecimal;
import java.util.List;

public final class StatisticsDtos {

    private StatisticsDtos() {
    }

    public record ScoreBucket(String label, String range, int count, BigDecimal percent) {
    }

    public record CourseStat(Long offeringId, String courseCode, String courseName, String teacherName,
                             String className, int gradedCount, BigDecimal average, BigDecimal passRate) {
    }

    public record MajorStat(Long majorId, String majorName, int gradedCount, BigDecimal average,
                            BigDecimal passRate, BigDecimal excellentRate) {
    }

    public record StatisticsView(
            Long termId,
            String termName,
            int publishedCount,
            int gradedCount,
            BigDecimal average,
            BigDecimal passRate,
            BigDecimal excellentRate,
            List<ScoreBucket> distribution,
            List<CourseStat> courseStats,
            List<MajorStat> majorStats
    ) {
    }

    public record AdminDashboard(
            int students,
            int teachers,
            int courses,
            int classes,
            int offerings,
            int pendingReviews,
            int pendingAppeals,
            int publishedGrades,
            Long currentTermId,
            String currentTermName,
            BigDecimal average,
            BigDecimal passRate,
            BigDecimal excellentRate,
            List<ScoreBucket> distribution,
            List<CourseStat> topCourses,
            List<MajorStat> majorStats,
            List<CommonDtos.TermOption> terms
    ) {
    }
}
