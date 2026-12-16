package com.hireflow.realtime.ws;

import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Real-time WebSocket handler for room signaling, presence, chat, and Yjs/code sync.
 * Broadcasts messages to all connected participants in the same roomCode.
 */
@Component
public class InterviewRoomWebSocketHandler extends TextWebSocketHandler {

    private final Map<String, Set<WebSocketSession>> roomSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) {
        String roomCode = extractRoomCode(session);
        roomSessions.computeIfAbsent(roomCode, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) throws IOException {
        String roomCode = extractRoomCode(session);
        Set<WebSocketSession> peers = roomSessions.getOrDefault(roomCode, Set.of());
        for (WebSocketSession peer : peers) {
            if (peer.isOpen() && !peer.getId().equals(session.getId())) {
                peer.sendMessage(message);
            }
        }
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        String roomCode = extractRoomCode(session);
        Set<WebSocketSession> peers = roomSessions.get(roomCode);
        if (peers != null) {
            peers.remove(session);
            if (peers.isEmpty()) {
                roomSessions.remove(roomCode);
            }
        }
    }

    public int getActiveConnectionCount() {
        return roomSessions.values().stream().mapToInt(Set::size).sum();
    }

    public int getActiveRoomCount() {
        return roomSessions.size();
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
