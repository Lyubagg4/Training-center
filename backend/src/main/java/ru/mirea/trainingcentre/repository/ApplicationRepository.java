package ru.mirea.trainingcentre.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.trainingcentre.domain.ApplicationStatus;
import ru.mirea.trainingcentre.domain.TrainingApplication;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApplicationRepository extends JpaRepository<TrainingApplication, UUID>,
        JpaSpecificationExecutor<TrainingApplication> {
    boolean existsByNumberIgnoreCase(String number);
    boolean existsByNumberIgnoreCaseAndIdNot(String number, UUID id);
    Optional<TrainingApplication> findByNumberIgnoreCase(String number);
    long countByArchivedFalse();
    long countByArchivedTrue();
    long countByArchivedFalseAndPaidTrue();
    long countByArchivedFalseAndStatus(ApplicationStatus status);

    @Query("select coalesce(avg(a.requestedHours), 0) from TrainingApplication a where a.archived = false and a.requestedHours is not null")
    BigDecimal averageHoursForActive();

    @Query("select coalesce(c.code, 'Без программы'), count(a) from TrainingApplication a left join a.course c " +
           "where a.archived = false group by c.code order by count(a) desc")
    List<Object[]> countActiveByCourse();

    @Query("select a.status, count(a) from TrainingApplication a where a.archived = false group by a.status order by count(a) desc")
    List<Object[]> countActiveByStatus();

    @Query("select a.priorityLevel, count(a) from TrainingApplication a where a.archived = false group by a.priorityLevel order by count(a) desc")
    List<Object[]> countActiveByPriority();
}
