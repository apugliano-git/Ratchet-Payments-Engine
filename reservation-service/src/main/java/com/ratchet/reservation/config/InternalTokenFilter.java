package com.ratchet.reservation.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Deja pasar solo a otros servicios de Ratchet, que comparten un token con este. */
class InternalTokenFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Ratchet-Service-Token";

    private final byte[] expectedToken;

    InternalTokenFilter(String expectedToken) {
        if (expectedToken.isBlank()) {
            throw new IllegalStateException("INTERNAL_AUTH_TOKEN must be set to protect /internal/**");
        }
        this.expectedToken = expectedToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = request.getHeader(HEADER);
        if (token == null || !MessageDigest.isEqual(expectedToken, token.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
