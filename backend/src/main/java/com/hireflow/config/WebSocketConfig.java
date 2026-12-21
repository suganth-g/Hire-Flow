package com.hireflow.config;

import com.hireflow.realtime.ws.InterviewRoomWebSocketHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.Arrays;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final InterviewRoomWebSocketHandler roomWebSocketHandler;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            InterviewRoomWebSocketHandler roomWebSocketHandler,
            @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000}") String allowedOriginsCsv) {
        this.roomWebSocketHandler = roomWebSocketHandler;
        this.allowedOrigins = Arrays.stream(allowedOriginsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
    }

    @Override
    public void registerWebSocketHandlers(@NonNull WebSocketHandlerRegistry registry) {
        registry.addHandler(roomWebSocketHandler, "/ws/rooms/{roomCode}")
                .setAllowedOrigins(allowedOrigins.length > 0 ? allowedOrigins : new String[]{"http://localhost:5173"});
    }
}
