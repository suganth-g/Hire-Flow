package com.hireflow.ecosystem.repository;

import com.hireflow.ecosystem.entity.OAuthTokenRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OAuthTokenRecordRepository extends JpaRepository<OAuthTokenRecord, Long> {
    Optional<OAuthTokenRecord> findByAccessTokenJti(String accessTokenJti);
    Optional<OAuthTokenRecord> findByRefreshTokenHash(String refreshTokenHash);
    List<OAuthTokenRecord> findByClientIdAndUserIdAndOrganizationId(String clientId, Long userId, Long organizationId);
    List<OAuthTokenRecord> findByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
}
