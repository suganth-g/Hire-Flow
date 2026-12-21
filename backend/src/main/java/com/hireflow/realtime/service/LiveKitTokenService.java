package com.hireflow.realtime.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Service
public class LiveKitTokenService {

    private final String apiKey;
    private final SecretKey secretKey;
    private final String livekitUrl;
    private final String stunUrls;
    private final String turnUrl;

    public LiveKitTokenService(
            @Value("${app.livekit.api-key:devkey}") String apiKey,
            @Value("${app.livekit.api-secret:secret-key-for-livekit-must-be-at-least-32-chars-long}") String apiSecret,
            @Value("${app.livekit.url:ws://localhost:7880}") String livekitUrl,
            @Value("${app.livekit.stun-urls:stun:stun.l.google.com:19302}") String stunUrls,
            @Value("${app.livekit.turn-url:}") String turnUrl) {
        this.apiKey = apiKey;
        this.secretKey = Keys.hmacShaKeyFor(apiSecret.getBytes(StandardCharsets.UTF_8));
        this.livekitUrl = livekitUrl;
        this.stunUrls = stunUrls;
        this.turnUrl = turnUrl != null ? turnUrl.trim() : "";
    }

    public String createRoomToken(String roomCode, String participantIdentity, String participantName, boolean canPublish) {
        return createRoomTokenForRegion(roomCode, participantIdentity, participantName, canPublish, "us-east-1");
    }

    public String createRoomTokenForRegion(
            String roomCode, String participantIdentity, String participantName,
            boolean canPublish, String regionCode) {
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
                .claim("region", regionCode != null ? regionCode : "us-east-1")
                .claim("video", videoGrant)
                .issuedAt(now)
                .expiration(exp)
                .signWith(secretKey)
                .compact();
    }

    public String getLivekitUrl() {
        return livekitUrl;
    }

    public List<String> getIceServerUrls() {
        if (!turnUrl.isEmpty()) {
            return List.of(stunUrls, turnUrl);
        }
        return List.of(stunUrls);
    }
}
