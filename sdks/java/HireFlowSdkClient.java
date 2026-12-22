package com.hireflow.sdk;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * HireFlow Official Java 17 SDK Foundation (v2.0.0-alpha).
 * Uses standard java.net.http.HttpClient with zero external dependencies.
 */
public class HireFlowSdkClient {

    private final String baseUrl;
    private final String apiKey;
    private final String bearerToken;
    private final HttpClient httpClient;

    public HireFlowSdkClient(String baseUrl, String apiKey, String bearerToken) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.bearerToken = bearerToken;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public HttpResponse<String> get(String path) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET();
        if (apiKey != null && !apiKey.isBlank()) builder.header("X-API-Key", apiKey);
        if (bearerToken != null && !bearerToken.isBlank()) builder.header("Authorization", "Bearer " + bearerToken);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    public static boolean verifyWebhookSignature(String secret, String header, String payload, long toleranceSec) throws Exception {
        if (secret == null || header == null || payload == null) return false;
        String ts = null;
        String v1 = null;
        for (String part : header.split(",")) {
            String trimmed = part.trim();
            if (trimmed.startsWith("t=")) ts = trimmed.substring(2);
            if (trimmed.startsWith("v1=")) v1 = trimmed.substring(3);
        }
        if (ts == null || v1 == null) return false;
        long epoch = Long.parseLong(ts);
        if (Math.abs((System.currentTimeMillis() / 1000L) - epoch) > toleranceSec) return false;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String expected = HexFormat.of().formatHex(mac.doFinal((ts + "." + payload).getBytes(StandardCharsets.UTF_8)));
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), v1.getBytes(StandardCharsets.UTF_8));
    }
}
