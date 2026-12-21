package com.hireflow.realtime.ws;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Real-time WebSocket handler for room signaling, presence, chat, and Yjs/code sync.
 * Isolates per-peer send failures, tracks reconnection attempts, and removes closed sessions.
 * For multi-replica horizontal scaling, front behind sticky-session load balancing and/or
 * bridge room broadcasts through Redis Pub/Sub (documented in docs/phase13/).
 */
@Component
public class InterviewRoomWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(InterviewRoomWebSocketHandler.class);

    private final Map<String, Set<WebSocketSession>> roomSessions = new ConcurrentHashMap<>();
    private final Map<String, Long> recentDisconnects = new ConcurrentHashMap<>();
    private final AtomicLong totalReconnects = new AtomicLong(0);

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) {
        String roomCode = extractRoomCode(session);
        Long lastClose = recentDisconnects.remove(roomCode);
        if (lastClose != null && (System.currentTimeMillis() - lastClose) < 60_000L) {
            totalReconnects.incrementAndGet();
        }
        roomSessions.computeIfAbsent(roomCode, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
        String roomCode = extractRoomCode(session);
        Set<WebSocketSession> peers = roomSessions.getOrDefault(roomCode, Set.of());
        for (WebSocketSession peer : peers) {
            if (peer.getId().equals(session.getId())) {
                continue;
            }
            if (!peer.isOpen()) {
                peers.remove(peer);
                continue;
            }
            try {
                synchronized (peer) {
                    peer.sendMessage(message);
                }
            } catch (Exception ex) {
                log.warn("Failed to deliver WebSocket frame to peer in room {}: {}", roomCode, ex.getClass().getSimpleName());
                peers.remove(peer);
            }
        }
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        String roomCode = extractRoomCode(session);
        recentDisconnects.put(roomCode, System.currentTimeMillis());
        Set<WebSocketSession> peers = roomSessions.get(roomCode);
        if (peers != null) {
            peers.remove(session);
            if (peers.isEmpty()) {
                roomSessions.remove(roomCode);
            }
        }
    }

    @Override
    public void handleTransportError(@NonNull WebSocketSession session, @NonNull Throwable exception) {
        String roomCode = extractRoomCode(session);
        log.warn("WebSocket transport error in room {}: {}", roomCode, exception.getClass().getSimpleName());
        Set<WebSocketSession> peers = roomSessions.get(roomCode);
        if (peers != null) {
            peers.remove(session);
        }
    }

    public int getActiveConnectionCount() {
        return roomSessions.values().stream().mapToInt(Set::size).sum();
    }

    public int getActiveRoomCount() {
        return roomSessions.size();
    }

    public long getTotalReconnects() {
        return totalReconnects.get();
    }

    private String extractRoomCode(WebSocketSession session) {
        if (session.getUri() == null || session.getUri().getPath() == null) {
            return "default";
        }
        String path = session.getUri().getPath();
        int idx = path.lastIndexOf('/');
        return idx >= 0 ? path.substring(idx + 1) : "default";
    }
}
