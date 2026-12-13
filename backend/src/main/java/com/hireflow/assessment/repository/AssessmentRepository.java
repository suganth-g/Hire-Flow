package com.hireflow.assessment.repository;

import com.hireflow.assessment.entity.Assessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AssessmentRepository extends JpaRepository<Assessment, Long> {
    @Query("""
            SELECT a FROM Assessment a
            WHERE (:difficulty IS NULL OR UPPER(a.difficulty) = UPPER(:difficulty))
              AND (:topic IS NULL OR LOWER(a.topic) LIKE LOWER(CONCAT('%', :topic, '%')))
              AND (:search IS NULL OR LOWER(a.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.description) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY a.id ASC
            """)
    List<Assessment> searchAssessments(
            @Param("difficulty") String difficulty,
            @Param("topic") String topic,
            @Param("search") String search
    );
}
