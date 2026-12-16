package com.hireflow.platform.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Production email delivery & SMTP health verification service.
 */
@Service
public class EmailService {

    private final boolean enabled;
    private final String host;
    private final int port;
    private final String fromAddress;

    public EmailService(
            @Value("${app.mail.enabled:false}") boolean enabled,
            @Value("${app.mail.host:}") String host,
            @Value("${app.mail.port:587}") int port,
            @Value("${app.mail.from:noreply@hireflow.example.com}") String fromAddress) {
        this.enabled = enabled;
        this.host = host != null ? host.trim() : "";
        this.port = port;
        this.fromAddress = fromAddress;
    }

    public boolean isConfigured() {
        return enabled && !host.isBlank();
    }

    public String getHost() {
        return host;
    }

    public String getFromAddress() {
        return fromAddress;
    }

    public boolean probeSmtpConnectivity() {
        if (!isConfigured()) {
            return false;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 1500);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
}
