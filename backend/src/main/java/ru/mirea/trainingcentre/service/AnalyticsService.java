package ru.mirea.trainingcentre.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.trainingcentre.dto.AnalyticsDtos.AnalyticsResponse;
import ru.mirea.trainingcentre.dto.AnalyticsDtos.NamedCount;
import ru.mirea.trainingcentre.repository.ApplicationRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class AnalyticsService {
    private final ApplicationRepository applications;

    public AnalyticsService(ApplicationRepository applications) {
        this.applications = applications;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse summary() {
        long total = applications.count();
        long active = applications.countByArchivedFalse();
        long archived = applications.countByArchivedTrue();
        long paid = applications.countByArchivedFalseAndPaidTrue();
        BigDecimal averageHours = applications.averageHoursForActive();
        if (averageHours != null) averageHours = averageHours.setScale(1, RoundingMode.HALF_UP);
        return new AnalyticsResponse(total, active, archived, paid, averageHours,
                map(applications.countActiveByCourse()),
                map(applications.countActiveByStatus()),
                map(applications.countActiveByPriority()));
    }

    private static List<NamedCount> map(List<Object[]> rows) {
        return rows.stream().map(row -> new NamedCount(String.valueOf(row[0]), ((Number) row[1]).longValue())).toList();
    }
}
