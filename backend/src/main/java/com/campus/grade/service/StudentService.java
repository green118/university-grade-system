package com.campus.grade.service;

import com.campus.grade.dto.StudentDtos;
import com.campus.grade.exception.ApiException;
import com.campus.grade.repository.AppealRepository;
import com.campus.grade.repository.BaseDataRepository;
import com.campus.grade.repository.StatisticsRepository;
import com.campus.grade.security.AuthUser;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StudentService {

    private static final BigDecimal SIXTY = new BigDecimal("60");
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private static int latestFirst(StudentDtos.StudentGradeRow left, StudentDtos.StudentGradeRow right) {
        if (left.publishedAt() == null && right.publishedAt() == null) {
            return 0;
        }
        if (left.publishedAt() == null) {
            return 1;
        }
        if (right.publishedAt() == null) {
            return -1;
        }
        return right.publishedAt().compareTo(left.publishedAt());
    }

    private record Aggregate(BigDecimal gpa, BigDecimal average, BigDecimal attemptedCredits,
                             BigDecimal earnedCredits, int passedCourses) {
    }

    private final StatisticsRepository statisticsRepository;
    private final AppealRepository appealRepository;
    private final BaseDataRepository baseDataRepository;

    public StudentService(StatisticsRepository statisticsRepository, AppealRepository appealRepository,
                          BaseDataRepository baseDataRepository) {
        this.statisticsRepository = statisticsRepository;
        this.appealRepository = appealRepository;
        this.baseDataRepository = baseDataRepository;
    }

    public Long requireStudentId(AuthUser user) {
        if (user.refId() == null) {
            throw ApiException.forbidden("当前账号未绑定学生档案");
        }
        return user.refId();
    }

    private StudentDtos.StudentProfile requireProfile(Long studentId) {
        return statisticsRepository.findStudentProfile(studentId)
                .orElseThrow(() -> ApiException.notFound("学生档案不存在或已被删除"));
    }

    private Aggregate aggregate(List<StudentDtos.StudentGradeRow> rows) {
        BigDecimal gradePointCredits = ZERO;
        BigDecimal weightedGradePoints = ZERO;
        BigDecimal attemptedCredits = ZERO;
        BigDecimal earnedCredits = ZERO;
        BigDecimal scoreSum = BigDecimal.ZERO;
        int gradedCount = 0;
        int passedCourses = 0;
        for (StudentDtos.StudentGradeRow row : rows) {
            if (row.gradePoint() != null) {
                attemptedCredits = attemptedCredits.add(row.credits());
                weightedGradePoints = weightedGradePoints.add(row.gradePoint().multiply(row.credits()));
                gradePointCredits = gradePointCredits.add(row.credits());
            }
            if (row.totalScore() != null) {
                scoreSum = scoreSum.add(row.totalScore());
                gradedCount++;
                if (row.totalScore().compareTo(SIXTY) >= 0) {
                    passedCourses++;
                    earnedCredits = earnedCredits.add(row.credits());
                }
            }
        }
        BigDecimal gpa = gradePointCredits.signum() > 0
                ? weightedGradePoints.divide(gradePointCredits, 2, RoundingMode.HALF_UP)
                : ZERO;
        BigDecimal average = gradedCount > 0
                ? scoreSum.divide(BigDecimal.valueOf(gradedCount), 2, RoundingMode.HALF_UP)
                : ZERO;
        return new Aggregate(gpa, average, attemptedCredits.setScale(1, RoundingMode.HALF_UP),
                earnedCredits.setScale(1, RoundingMode.HALF_UP), passedCourses);
    }

    public List<StudentDtos.StudentGradeRow> listGrades(AuthUser user, Long termId) {
        Long studentId = requireStudentId(user);
        if (termId != null && statisticsRepository.findTermInfo(termId).isEmpty()) {
            throw ApiException.notFound("所选学期不存在");
        }
        return statisticsRepository.findPublishedGradesByStudent(studentId, termId);
    }

    public StudentDtos.StudentDashboard getDashboard(AuthUser user) {
        Long studentId = requireStudentId(user);
        StudentDtos.StudentProfile profile = requireProfile(studentId);
        List<StudentDtos.StudentGradeRow> all = statisticsRepository.findPublishedGradesByStudent(studentId, null);
        Aggregate aggregate = aggregate(all);
        List<StudentDtos.StudentGradeRow> recent = all.stream()
                .sorted(StudentService::latestFirst)
                .limit(6)
                .toList();
        long pendingAppeals = appealRepository.countPendingByStudent(studentId);
        String currentTermName = baseDataRepository.findCurrentTermId()
                .flatMap(baseDataRepository::findTerm)
                .map(row -> row.name())
                .orElse(null);
        return new StudentDtos.StudentDashboard(profile, aggregate.gpa(), aggregate.average(), all.size(),
                aggregate.attemptedCredits(), aggregate.earnedCredits(), (int) pendingAppeals, currentTermName, recent);
    }

    public StudentDtos.TranscriptResponse getTranscript(AuthUser user) {
        Long studentId = requireStudentId(user);
        StudentDtos.StudentProfile profile = requireProfile(studentId);
        List<StudentDtos.StudentGradeRow> all = statisticsRepository.findPublishedGradesByStudent(studentId, null);
        Aggregate overall = aggregate(all);
        Map<Long, List<StudentDtos.StudentGradeRow>> byTerm = all.stream().collect(Collectors.groupingBy(
                StudentDtos.StudentGradeRow::termId, LinkedHashMap::new, Collectors.toList()));
        List<StudentDtos.TranscriptTerm> terms = new ArrayList<>();
        for (StatisticsRepository.TermInfo term : statisticsRepository.listTermInfos()) {
            List<StudentDtos.StudentGradeRow> rows = byTerm.get(term.id());
            if (rows == null || rows.isEmpty()) {
                continue;
            }
            List<StudentDtos.StudentGradeRow> sortedRows = rows.stream()
                    .sorted((left, right) -> left.courseCode().compareTo(right.courseCode()))
                    .toList();
            Aggregate termAggregate = aggregate(sortedRows);
            terms.add(new StudentDtos.TranscriptTerm(term.id(), term.name(), term.startDate(), term.endDate(),
                    sortedRows, termAggregate.gpa(), termAggregate.average(), termAggregate.attemptedCredits(),
                    termAggregate.earnedCredits()));
        }
        return new StudentDtos.TranscriptResponse(profile, overall.gpa(), overall.attemptedCredits(),
                overall.earnedCredits(), overall.passedCourses(), terms);
    }
}
