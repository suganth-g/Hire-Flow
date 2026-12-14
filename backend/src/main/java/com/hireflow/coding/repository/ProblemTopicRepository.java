package com.hireflow.coding.repository;

import com.hireflow.coding.entity.ProblemTopic;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProblemTopicRepository extends JpaRepository<ProblemTopic, Long> {
    List<ProblemTopic> findByProblemId(Long problemId);
}
