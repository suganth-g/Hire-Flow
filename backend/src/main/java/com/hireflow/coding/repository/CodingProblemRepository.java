package com.hireflow.coding.repository;

import com.hireflow.coding.entity.CodingProblem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CodingProblemRepository extends JpaRepository<CodingProblem, Long> {
    Optional<CodingProblem> findBySlug(String slug);

    @Query("""
            SELECT DISTINCT p FROM CodingProblem p
            LEFT JOIN ProblemTopic t ON t.problem.id = p.id
            WHERE p.archived = false
              AND (:difficulty IS NULL OR UPPER(p.difficulty) = UPPER(:difficulty))
              AND (:topic IS NULL OR LOWER(t.topic) = LOWER(:topic))
              AND (:search IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.description) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY p.id ASC
            """)
    List<CodingProblem> searchProblems(
            @Param("difficulty") String difficulty,
            @Param("topic") String topic,
            @Param("search") String search
    );
}
