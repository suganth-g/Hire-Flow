package com.hireflow.coding.repository;

import com.hireflow.coding.entity.CodingLanguage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CodingLanguageRepository extends JpaRepository<CodingLanguage, Long> {
    List<CodingLanguage> findByEnabledTrueOrderByIdAsc();
    Optional<CodingLanguage> findByNameIgnoreCase(String name);
}
