package com.campus.grade.service;

import com.campus.grade.dto.CommonDtos;
import com.campus.grade.dto.StatisticsDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.AppealRepository;
import com.campus.grade.repository.BaseDataRepository;
import com.campus.grade.repository.StatisticsRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StatisticsService {

    private static final BigDecimal SIXTY = new BigDecimal("60");
    private static final BigDecimal EIGHTY = new BigDecimal("80");
    private static final BigDecimal EIGHTY_NINE_NINE = new BigDecimal("90");
    private static final BigDecimal SEVENTY = new BigDecimal("70");
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private record Totals(int gradedCount, BigDecimal average, BigDecimal passRate, BigDecimal excellentRate) {
    }

    private final StatisticsRepository statisticsRepository;
    private final BaseDataRepository baseDataRepository;
    private final AppealRepository appealRepository;

    public StatisticsService(StatisticsRepository statisticsRepository, BaseDataRepository baseDataRepository,
                             AppealRepository appealRepository) {
        this.statisticsRepository = statisticsRepository;
        this.baseDataRepository = baseDataRepository;
        this.appealRepository = appealRepository;
    }

    private BigDecimal percentage(long numerator, long denominator) {
        if (denominator <= 0) {
            return ZERO;
        }
        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private Totals totals(List<StatisticsRepository.GradeFact> facts) {
        BigDecimal sum = BigDecimal.ZERO;
        int graded = 0;
        int passed = 0;
        int excellent = 0;
        for (StatisticsRepository.GradeFact fact : facts) {
            if (fact.totalScore() == null) {
                continue;
            }
            graded++;
            sum = sum.add(fact.totalScore());
            if (fact.totalScore().compareTo(SIXTY) >= 0) {
                passed++;
            }
            if (fact.totalScore().compareTo(EIGHTY_NINE_NINE) >= 0) {
                excellent++;
            }
        }
        BigDecimal average = graded > 0
                ? sum.divide(BigDecimal.valueOf(graded), 2, RoundingMode.HALF_UP)
                : ZERO;
        return new Totals(graded, average, percentage(passed, graded), percentage(excellent, graded));
    }

    private List<StatisticsDtos.ScoreBucket> distribution(List<StatisticsRepository.GradeFact> facts, int graded) {
        int excellent = 0;
        int good = 0;
        int medium = 0;
        int pass = 0;
        int fail = 0;
        for (StatisticsRepository.GradeFact fact : facts) {
            if (fact.totalScore() == null) {
                continue;
            }
            BigDecimal score = fact.totalScore();
            if (score.compareTo(EIGHTY_NINE_NINE) >= 0) {
                excellent++;
            } else if (score.compareTo(EIGHTY) >= 0) {
                good++;
            } else if (score.compareTo(SEVENTY) >= 0) {
                medium++;
            } else if (score.compareTo(SIXTY) >= 0) {
                pass++;
            } else {
                fail++;
            }
        }
        return List.of(
                new StatisticsDtos.ScoreBucket("优秀", "90–100", excellent, percentage(excellent, graded)),
                new StatisticsDtos.ScoreBucket("良好", "80–89.9", good, percentage(good, graded)),
                new StatisticsDtos.ScoreBucket("中等", "70–79.9", medium, percentage(medium, graded)),
                new StatisticsDtos.ScoreBucket("及格", "60–69.9", pass, percentage(pass, graded)),
                new StatisticsDtos.ScoreBucket("不及格", "<60", fail, percentage(fail, graded))
        );
    }

    public StatisticsDtos.StatisticsView getStatistics(Long requestedTermId) {
        List<CommonDtos.TermOption> terms = baseDataRepository.listTermOptions();
        if (terms.isEmpty()) {
            if (requestedTermId != null) {
                throw ApiException.notFound("所选学期不存在");
            }
            return new StatisticsDtos.StatisticsView(null, null, 0, 0, ZERO, ZERO, ZERO, List.of(), List.of(), List.of());
        }
        CommonDtos.TermOption selected;
        if (requestedTermId != null) {
            selected = terms.stream().filter(term -> term.id().equals(requestedTermId)).findFirst()
                    .orElseThrow(() -> ApiException.notFound("所选学期不存在"));
        } else {
            selected = terms.stream().filter(CommonDtos.TermOption::current).findFirst().orElse(terms.getFirst());
        }
        List<StatisticsRepository.GradeFact> facts = statisticsRepository.findPublishedGradeFacts(selected.id());
        Totals totals = totals(facts);

        Map<Long, List<StatisticsRepository.GradeFact>> byOffering = facts.stream().collect(Collectors.groupingBy(
                StatisticsRepository.GradeFact::offeringId, LinkedHashMap::new, Collectors.toList()));
        List<StatisticsDtos.CourseStat> courseStats = new ArrayList<>();
        for (List<StatisticsRepository.GradeFact> group : byOffering.values()) {
            StatisticsRepository.GradeFact first = group.getFirst();
            Totals courseTotals = totals(group);
            courseStats.add(new StatisticsDtos.CourseStat(first.offeringId(), first.courseCode(), first.courseName(),
                    first.teacherName(), first.className(), courseTotals.gradedCount(), courseTotals.average(),
                    courseTotals.passRate()));
        }
        courseStats.sort((left, right) -> {
            int byAverage = right.average().compareTo(left.average());
            return byAverage != 0 ? byAverage : left.courseCode().compareTo(right.courseCode());
        });

        Map<Long, List<StatisticsRepository.GradeFact>> byMajor = facts.stream().collect(Collectors.groupingBy(
                StatisticsRepository.GradeFact::majorId, LinkedHashMap::new, Collectors.toList()));
        List<StatisticsDtos.MajorStat> majorStats = new ArrayList<>();
        for (List<StatisticsRepository.GradeFact> group : byMajor.values()) {
            StatisticsRepository.GradeFact first = group.getFirst();
            Totals majorTotals = totals(group);
            majorStats.add(new StatisticsDtos.MajorStat(first.majorId(), first.majorName(),
                    majorTotals.gradedCount(), majorTotals.average(), majorTotals.passRate(),
                    majorTotals.excellentRate()));
        }
        majorStats.sort((left, right) -> left.majorId().compareTo(right.majorId()));
        return new StatisticsDtos.StatisticsView(selected.id(), selected.name(), facts.size(), totals.gradedCount(),
                totals.average(), totals.passRate(), totals.excellentRate(), distribution(facts, totals.gradedCount()),
                courseStats, majorStats);
    }

    public StatisticsDtos.AdminDashboard getAdminDashboard() {
        List<CommonDtos.TermOption> terms = baseDataRepository.listTermOptions();
        StatisticsDtos.StatisticsView view = getStatistics(null);
        List<StatisticsDtos.CourseStat> topCourses = view.courseStats().stream()
                .filter(course -> course.gradedCount() > 0)
                .limit(5)
                .toList();
        return new StatisticsDtos.AdminDashboard(
                (int) statisticsRepository.countStudents(),
                (int) statisticsRepository.countTeachers(),
                (int) statisticsRepository.countCourses(),
                (int) statisticsRepository.countClasses(),
                (int) statisticsRepository.countOfferings(),
                (int) statisticsRepository.countSubmittedOfferings(),
                (int) appealRepository.countPending(),
                (int) statisticsRepository.countPublishedGrades(),
                view.termId(), view.termName(), view.average(), view.passRate(), view.excellentRate(),
                view.distribution(), topCourses, view.majorStats(), terms);
    }
}
