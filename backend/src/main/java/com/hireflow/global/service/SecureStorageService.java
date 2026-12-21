package com.hireflow.global.service;

import com.hireflow.common.exception.ApiException;
import com.hireflow.common.exception.ResourceNotFoundException;
import com.hireflow.global.entity.StorageObjectMetadata;
import com.hireflow.global.repository.StorageObjectMetadataRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Secure regional object-storage metadata, SHA-256 integrity hashing, retention policies,
 * and short-lived HMAC signed URL generation/verification.
 * Confidential candidate resumes, scorecards, and interview recordings are NEVER public or CDN-cached.
 */
@Service
public class SecureStorageService {

    public static final Set<String> PRIVATE_CLASSIFICATIONS = Set.of(
            "PRIVATE_CANDIDATE", "PRIVATE_RESUME", "PRIVATE_RECORDING", "PRIVATE_SCORECARD", "PRIVATE_EXPORT"
    );

    public record SignedUrlDto(
            String objectKey,
            String url,
            String expiresAt,
            String cacheControlHeader,
            boolean cdnCacheable,
            String regionCode
    ) {}

    public record StorageSummaryDto(
            String provider,
            String regionCode,
            long totalObjects,
            long totalSizeBytes,
            long privateObjects,
            long publicAssetObjects,
            long diskFreeMb,
            boolean storageWritable,
            List<StorageObjectMetadata> recentObjects
    ) {}

    private final StorageObjectMetadataRepository metaRepo;
    private final String signingSecret;
    private final String storageProvider;
    private final String localRegionCode;
    private final Path uploadDir;

    public SecureStorageService(
            StorageObjectMetadataRepository metaRepo,
            @Value("${app.jwt.secret}") String signingSecret,
            @Value("${app.storage.provider:LOCAL}") String storageProvider,
            @Value("${app.region.code:us-east-1}") String localRegionCode,
            @Value("${app.upload.dir:uploads}") String uploadDir) {
        this.metaRepo = metaRepo;
        this.signingSecret = signingSecret + ":storage-signed-url-v1";
        this.storageProvider = storageProvider;
        this.localRegionCode = localRegionCode;
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public String computeSha256(byte[] content) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(content != null ? content : new byte[0]));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public String sanitizeObjectKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Object key is required");
        }
        String normalized = rawKey.replace("\\", "/").trim();
        if (normalized.contains("..") || normalized.startsWith("/") || normalized.contains("\0")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid object key (path traversal rejected)");
        }
        return normalized;
    }

    @Transactional
    public StorageObjectMetadata registerObject(
            Long organizationId, Long ownerUserId, String rawKey, String classification,
            String contentType, long sizeBytes, String sha256Checksum, int retentionDays) {
        String objectKey = sanitizeObjectKey(rawKey);
        String cls = (classification == null || classification.isBlank()) ? "PRIVATE_CANDIDATE" : classification.trim().toUpperCase(Locale.ROOT);
        boolean isPrivate = PRIVATE_CLASSIFICATIONS.contains(cls) || cls.startsWith("PRIVATE");

        StorageObjectMetadata meta = metaRepo.findByObjectKey(objectKey).orElseGet(StorageObjectMetadata::new);
        meta.setOrganizationId(organizationId);
        meta.setOwnerUserId(ownerUserId);
        meta.setObjectKey(objectKey);
        meta.setClassification(cls);
        meta.setStorageProvider(storageProvider);
        meta.setRegionCode(localRegionCode);
        meta.setContentType(contentType);
        meta.setSizeBytes(Math.max(0L, sizeBytes));
        meta.setSha256Checksum(sha256Checksum != null ? sha256Checksum : computeSha256(new byte[0]));
        // Confidential objects are strictly forbidden from public CDN caching
        meta.setCdnCacheable(!isPrivate && "PUBLIC_ASSET".equals(cls));
        meta.setRetentionExpiresAt(retentionDays > 0 ? Instant.now().plus(retentionDays, ChronoUnit.DAYS) : null);
        return metaRepo.save(meta);
    }

    @Transactional(readOnly = true)
    public SignedUrlDto issueSignedUrl(String rawKey, Long requestingOrgId, int ttlSeconds) {
        String objectKey = sanitizeObjectKey(rawKey);
        StorageObjectMetadata meta = metaRepo.findByObjectKey(objectKey)
                .orElseThrow(() -> new ResourceNotFoundException("Storage object not found"));
        if (meta.getOrganizationId() != null && requestingOrgId != null && !meta.getOrganizationId().equals(requestingOrgId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Cross-tenant signed URL access denied");
        }
        int safeTtl = Math.max(30, Math.min(ttlSeconds, 900)); // max 15 min
        long expiresEpoch = Instant.now().plusSeconds(safeTtl).getEpochSecond();
        String sig = sign(objectKey, expiresEpoch, meta.getOrganizationId());
        String cacheHeader = meta.isCdnCacheable()
                ? "public, max-age=86400"
                : "private, no-store, no-cache, must-revalidate";
        String url = "/api/v1/global/storage/download?key=" + java.net.URLEncoder.encode(objectKey, StandardCharsets.UTF_8)
                + "&expires=" + expiresEpoch
                + "&orgId=" + (meta.getOrganizationId() != null ? meta.getOrganizationId() : 0)
                + "&sig=" + sig;
        return new SignedUrlDto(objectKey, url, Instant.ofEpochSecond(expiresEpoch).toString(), cacheHeader, meta.isCdnCacheable(), meta.getRegionCode());
    }

    public boolean verifySignedUrl(String objectKey, long expiresEpoch, Long orgId, String providedSignature) {
        if (providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        if (Instant.now().getEpochSecond() > expiresEpoch) {
            return false;
        }
        String expected = sign(objectKey, expiresEpoch, orgId == null || orgId == 0 ? null : orgId);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSignature.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Transactional(readOnly = true)
    public StorageSummaryDto getStorageSummary() {
        List<StorageObjectMetadata> all = metaRepo.findTop100ByOrderByCreatedAtDesc();
        long totalBytes = all.stream().mapToLong(StorageObjectMetadata::getSizeBytes).sum();
        long privateCount = all.stream().filter(m -> !m.isCdnCacheable()).count();
        long publicCount = all.stream().filter(StorageObjectMetadata::isCdnCacheable).count();
        boolean writable = false;
        long freeMb = 0L;
        try {
            Files.createDirectories(uploadDir);
            writable = Files.isWritable(uploadDir);
            freeMb = uploadDir.toFile().getUsableSpace() / (1024 * 1024);
        } catch (Exception ignored) {
            writable = false;
        }
        return new StorageSummaryDto(
                storageProvider, localRegionCode, all.size(), totalBytes,
                privateCount, publicCount, freeMb, writable, all
        );
    }

    private String sign(String objectKey, long expiresEpoch, Long orgId) {
        try {
            String payload = objectKey + "|" + expiresEpoch + "|" + (orgId != null ? orgId : 0);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign storage URL", ex);
        }
    }
}
