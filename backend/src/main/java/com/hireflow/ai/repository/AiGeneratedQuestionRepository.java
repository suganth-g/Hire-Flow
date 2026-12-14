package com.hireflow.ai.repository;

import com.hireflow.ai.entity.AiGeneratedQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AiGeneratedQuestionRepository extends JpaRepository<AiGeneratedQuestion, Long> {
    List<AiGeneratedQuestion> findAllByOrderByCreatedAtDesc();
}
