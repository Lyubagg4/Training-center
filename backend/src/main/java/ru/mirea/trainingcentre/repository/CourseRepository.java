package ru.mirea.trainingcentre.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.trainingcentre.domain.Course;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseRepository extends JpaRepository<Course, UUID> {
    Optional<Course> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
    List<Course> findAllByOrderByCodeAsc();
    List<Course> findByActiveTrueOrderByCodeAsc();
}
