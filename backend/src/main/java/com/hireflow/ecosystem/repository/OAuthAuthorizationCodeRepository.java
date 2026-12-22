package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.OAuthAuthorizationCode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface OAuthAuthorizationCodeRepository extends JpaRepository<OAuthAuthorizationCode, Long> {
    Optional<OAuthAuthorizationCode> findByCodeHash(String codeHash);
}
