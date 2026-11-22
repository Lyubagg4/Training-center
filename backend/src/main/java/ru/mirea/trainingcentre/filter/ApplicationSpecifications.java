package ru.mirea.trainingcentre.filter;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.trainingcentre.domain.Course;
import ru.mirea.trainingcentre.domain.TrainingApplication;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ApplicationSpecifications {
    private ApplicationSpecifications() { }

    public static Specification<TrainingApplication> from(ApplicationFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            query.distinct(true);

            if (filter.archived() != null) predicates.add(cb.equal(root.get("archived"), filter.archived()));
            if (filter.status() != null) predicates.add(cb.equal(root.get("status"), filter.status()));
            if (filter.paid() != null) predicates.add(cb.equal(root.get("paid"), filter.paid()));
            if (filter.priority() != null) predicates.add(cb.equal(root.get("priorityLevel"), filter.priority()));

            Join<TrainingApplication, Course> courseJoin = root.join("course", JoinType.LEFT);
            if (filter.course() != null) {
                predicates.add(cb.like(cb.lower(courseJoin.get("code")), "%" + escape(filter.course()) + "%", '\\'));
            }
            if (filter.tag() != null) {
                Join<TrainingApplication, String> tagJoin = root.joinSet("tags", JoinType.LEFT);
                predicates.add(cb.equal(cb.lower(tagJoin), filter.tag().toLowerCase(Locale.ROOT)));
            }
            if (filter.freeText() != null && !filter.freeText().isBlank()) {
                String like = "%" + escape(filter.freeText()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("participantName")), like, '\\'),
                        cb.like(cb.lower(root.get("email")), like, '\\'),
                        cb.like(cb.lower(root.get("number")), like, '\\'),
                        cb.like(cb.lower(courseJoin.get("code")), like, '\\')));
            }
            filter.hours().forEach(constraint -> predicates.add(switch (constraint.operator()) {
                case LT -> cb.lessThan(root.get("requestedHours"), constraint.value());
                case LTE -> cb.lessThanOrEqualTo(root.get("requestedHours"), constraint.value());
                case EQ -> cb.equal(root.get("requestedHours"), constraint.value());
                case GTE -> cb.greaterThanOrEqualTo(root.get("requestedHours"), constraint.value());
                case GT -> cb.greaterThan(root.get("requestedHours"), constraint.value());
            }));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escape(String value) {
        return value.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
