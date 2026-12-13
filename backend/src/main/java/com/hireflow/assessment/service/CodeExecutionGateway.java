package com.hireflow.assessment.service;

import com.hireflow.assessment.entity.TestCase;

import java.util.List;

public interface CodeExecutionGateway {

    record CaseEvaluation(
            Long testCaseId,
            boolean passed,
            String actualOutput,
            String errorMessage,
            long executionTimeMs
    ) {}

    List<CaseEvaluation> evaluate(String language, String sourceCode, List<TestCase> testCases);
}
