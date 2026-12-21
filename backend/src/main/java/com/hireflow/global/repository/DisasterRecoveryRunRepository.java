package com.hireflow.global.repository;

import com.hireflow.global.entity.DisasterRecoveryRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DisasterRecoveryRunRepository extends JpaRepository<DisasterRecoveryRun, Long> {
    List<DisasterRecoveryRun> findAllByOrderByCreatedAtDesc();
}
