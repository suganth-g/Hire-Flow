package com.hireflow.ecosystem.service;

import com.hireflow.common.exception.ApiException;
import com.hireflow.ecosystem.entity.IntegrationAuditEvent;
import com.hireflow.ecosystem.repository.IntegrationAuditEventRepository;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Cryptographic helpers (AES-256-GCM secret storage, SHA-256 token hashing,
 * PKCE S256 verification, HMAC-SHA256 webhook signatures), SSRF / DNS-rebinding
 * defense, and white-label CSS/XSS sanitization.
 */
@Service
public class EcosystemSecurityService {

    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Pattern DANGEROUS_MARKUP_PATTERN = Pattern.compile(
            "(?i)(<\\s*script|javascript:|data:text/html|vbscript:|onerror\\s*=|onload\\s*=|expression\\s*\\(|@import|\\{|\\})"
    );
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final byte[] aesKeyBytes;
    private final boolean allowLoopbackForTest;
    private final IntegrationAuditEventRepository auditRepo;

    public EcosystemSecurityService(
            @Value("${app.jwt.secret}") String jwtSecret,
            @Value("${app.ecosystem.encryption-key:}") String encryptionKey,
            @Value("${app.ecosystem.webhooks.allow-localhost-for-test:false}") boolean allowLoopbackForTest,
            IntegrationAuditEventRepository auditRepo) {
        this.allowLoopbackForTest = allowLoopbackForTest;
        this.auditRepo = auditRepo;
        String seed = (encryptionKey != null && !encryptionKey.isBlank()) ? encryptionKey : (jwtSecret + ":phase14-aes");
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            this.aesKeyBytes = sha.digest(seed.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public String generateRandomToken(String prefix, int byteLen) {
        byte[] bytes = new byte[Math.max(16, byteLen)];
        SECURE_RANDOM.nextBytes(bytes);
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String sha256Hex(String input) {
        if (input == null) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public String computePkceS256Challenge(String codeVerifier) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public String encryptSecret(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) {
            return null;
        }
        try {
            byte[] iv = new byte[12];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKeyBytes, "AES"), new GCMParameterSpec(128, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return "v1:" + Base64.getEncoder().encodeToString(iv) + ":" + Base64.getEncoder().encodeToString(ciphertext);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to encrypt secret", ex);
        }
    }

    public String decryptSecret(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return null;
        }
        if (!encoded.startsWith("v1:")) {
            return encoded;
        }
        try {
            String[] parts = encoded.split(":", 3);
            if (parts.length != 3) {
                throw new IllegalArgumentException("Malformed encrypted payload");
            }
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] ciphertext = Base64.getDecoder().decode(parts[2]);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKeyBytes, "AES"), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to decrypt secret", ex);
        }
    }

    public String signWebhookPayload(String signingSecret, long timestampEpochSec, String payload) {
        try {
            String signed = timestampEpochSec + "." + payload;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String hex = HexFormat.of().formatHex(mac.doFinal(signed.getBytes(StandardCharsets.UTF_8)));
            return "t=" + timestampEpochSec + ",v1=" + hex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign webhook payload", ex);
        }
    }

    public boolean verifyWebhookSignature(String signingSecret, String header, String payload, long toleranceSeconds) {
        if (signingSecret == null || header == null || payload == null) {
            return false;
        }
        String tsPart = null;
        String sigPart = null;
        for (String token : header.split(",")) {
            String trimmed = token.trim();
            if (trimmed.startsWith("t=")) tsPart = trimmed.substring(2);
            if (trimmed.startsWith("v1=")) sigPart = trimmed.substring(3);
        }
        if (tsPart == null || sigPart == null) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(tsPart);
        } catch (NumberFormatException ex) {
            return false;
        }
        long now = System.currentTimeMillis() / 1000L;
        if (Math.abs(now - ts) > Math.max(30L, toleranceSeconds)) {
            return false;
        }
        String expectedHeader = signWebhookPayload(signingSecret, ts, payload);
        String expectedSig = expectedHeader.substring(expectedHeader.indexOf("v1=") + 3);
        return constantTimeEquals(expectedSig, sigPart);
    }

    /**
     * SSRF & DNS-rebinding protection: validates scheme, host, and resolved IPs.
     * Re-run immediately before outbound HTTP delivery.
     */
    public InetAddress[] validateExternalWebhookUrl(String rawUrl, boolean requireHttps) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Destination URL is required");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid destination URL");
        }
        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!Set.of("http", "https").contains(scheme)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only HTTP/HTTPS URLs are permitted");
        }
        if (requireHttps && !"https".equals(scheme) && !allowLoopbackForTest) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HTTPS is required for webhook endpoints");
        }
        if (uri.getUserInfo() != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Embedded credentials in URL are prohibited");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "URL host is required");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (lowerHost.endsWith(".local") || lowerHost.endsWith(".internal")
                || lowerHost.equals("metadata.google.internal")
                || lowerHost.equals("169.254.169.254")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Prohibited internal/metadata destination host: " + host);
        }
        if (!allowLoopbackForTest && (lowerHost.equals("localhost") || lowerHost.equals("127.0.0.1") || lowerHost.equals("::1"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Loopback webhook targets are blocked by SSRF policy");
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "DNS resolution returned no addresses");
            }
            for (InetAddress addr : addresses) {
                if (isBlockedAddress(addr)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                            "Webhook destination resolves to blocked private/internal IP range");
                }
            }
            return addresses;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to resolve webhook hostname: " + host);
        }
    }

    private boolean isBlockedAddress(InetAddress addr) {
        if (allowLoopbackForTest && addr.isLoopbackAddress()) {
            return false;
        }
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress() || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] raw = addr.getAddress();
        if (raw.length == 4) {
            int b0 = raw[0] & 0xFF;
            int b1 = raw[1] & 0xFF;
            // Carrier-grade NAT 100.64.0.0/10
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return true;
        }
        if (addr instanceof Inet6Address) {
            int b0 = raw[0] & 0xFF;
            // IPv6 Unique Local Address fc00::/7
            if ((b0 & 0xFE) == 0xFC) return true;
        }
        return false;
    }

    public String validateHexColor(String color, String fallback) {
        if (color == null || color.isBlank()) {
            return fallback;
        }
        String trimmed = color.trim();
        if (!HEX_COLOR_PATTERN.matcher(trimmed).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid hex color (expected #RRGGBB): " + trimmed);
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }

    public String sanitizeBrandingText(String value, int maxLen) {
        if (value == null) return null;
        String trimmed = value.trim();
        if (DANGEROUS_MARKUP_PATTERN.matcher(trimmed).find()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsafe markup or CSS injection pattern rejected in branding input");
        }
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    public String validateSafeAssetUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) return null;
        String trimmed = rawUrl.trim();
        if (DANGEROUS_MARKUP_PATTERN.matcher(trimmed).find()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsafe asset URL rejected");
        }
        if (trimmed.startsWith("/")) {
            return trimmed;
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if (!Set.of("https", "http").contains(scheme)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Asset URL must use https://, http://, or relative / path");
            }
            return trimmed;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid asset URL");
        }
    }

    @Transactional
    public void recordAudit(
            Long orgId, String actorEmail, String category, String eventType,
            String resourceType, String resourceId, String severity, String details) {
        IntegrationAuditEvent evt = new IntegrationAuditEvent();
        evt.setOrganizationId(orgId);
        evt.setActorEmail(actorEmail != null ? actorEmail : "system");
        evt.setCategory(category);
        evt.setEventType(eventType);
        evt.setResourceType(resourceType);
        evt.setResourceId(resourceId);
        evt.setSeverity(severity != null ? severity : "INFO");
        evt.setDetails(details);
        evt.setCorrelationId(MDC.get("correlationId"));
        auditRepo.save(evt);
    }
}
