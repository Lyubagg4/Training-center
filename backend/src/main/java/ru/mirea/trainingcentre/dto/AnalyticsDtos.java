package ru.mirea.trainingcentre.dto;

import java.math.BigDecimal;
import java.util.List;

public final class AnalyticsDtos {
    private AnalyticsDtos() {
    }

    public record NamedCount(String name, long count) {
    }

    public record AnalyticsResponse(
            long total,
            long active,
            long archived,
            long paid,
            BigDecimal averageHours,
            List<NamedCount> byCourse,
            List<NamedCount> byStatus,
            List<NamedCount> byPriority) {
    }
}
