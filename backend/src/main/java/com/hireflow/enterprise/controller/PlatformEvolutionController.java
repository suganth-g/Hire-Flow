package com.hireflow.enterprise.controller;

import com.hireflow.common.dto.ApiResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/platform")
public class PlatformEvolutionController {

    private final JdbcTemplate jdbcTemplate;

    public PlatformEvolutionController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/feature-flags")
    public ResponseEntityWrapper<List<Map<String, Object>>> getFeatureFlags() {
        List<Map<String, Object>> flags = jdbcTemplate.queryForList(
                "SELECT id, flag_key, description, enabled FROM feature_flags ORDER BY id ASC"
        );
        return new ResponseEntityWrapper<>(ApiResponse.ok(flags));
    }

    public static class ResponseEntityWrapper<T> extends org.springframework.http.ResponseEntity<ApiResponse<T>> {
        public ResponseEntityWrapper(ApiResponse<T> body) {
            super(body, org.springframework.http.HttpStatus.OK);
        }
    }
}
