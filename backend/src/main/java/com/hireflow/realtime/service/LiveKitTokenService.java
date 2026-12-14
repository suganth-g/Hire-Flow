package com.hireflow.realtime.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Service
public class LiveKitTokenService {

    private final String apiKey;
    private final SecretKey secretKey;
    private final String livekitUrl;

    public LiveKitTokenService(
            @Value("${app.livekit.api-key:devkey}") String apiKey,
            @Value("${app.livekit.api-secret:secret-key-for-livekit-must-be-at-least-32-chars-long}") String apiSecret,
            @Value("${app.livekit.url:ws://localhost:7880}") String livekitUrl) {
        this.apiKey = apiKey;
        this.secretKey = Keys.hmacShaKeyFor(apiSecret.getBytes(StandardCharsets.UTF_8));
        this.livekitUrl = livekitUrl;
    }

    public String createRoomToken(String roomCode, String participantIdentity, String participantName, boolean canPublish) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + 3600_000L);

        Map<String, Object> videoGrant = Map.of(
                "roomJoin", true,
                "room", roomCode,
                "canPublish", canPublish,
                "canSubscribe", true,
                "canPublishData", true
        );

        return Jwts.builder()
                .issuer(apiKey)
                .subject(participantIdentity)
                .claim("name", participantName)
                .claim("video", videoGrant)
                .issuedAt(now)
                .expiration(exp)
                .signWith(secretKey)
                .compact();
    }

    public String getLivekitUrl() {
        return livekitUrl;
    }
}
