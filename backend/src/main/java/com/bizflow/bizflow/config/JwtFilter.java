package com.bizflow.bizflow.config;

import com.bizflow.bizflow.service.authentication.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
public class JwtFilter extends OncePerRequestFilter {
    private static final String BEARER_PREFIX = "Bearer ";
    /** Request attribute set when a token was sent but rejected; read by {@link RestSecurityErrorHandler}. */
    static final String INVALID_TOKEN_ATTRIBUTE = JwtFilter.class.getName() + ".INVALID_TOKEN";

    @Autowired
    private JwtService jwtService;

    /**
     * Authenticates the request from its Bearer token and BUSINESS_ID header. Invalid or expired
     * tokens leave the request unauthenticated, so protected routes answer 401 via the entry point.
     */
    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String token = extractBearerToken(request);
        String businessId = extractBusinessId(request);

        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Authentication authentication = jwtService.authenticate(token, businessId);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (Exception ex) {
                log.debug("Rejected bearer token: {}", ex.getMessage());
                request.setAttribute(INVALID_TOKEN_ATTRIBUTE, Boolean.TRUE);
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    private String extractBusinessId(HttpServletRequest request) {
        String header = request.getHeader("BUSINESS_ID");
        if (header == null || header.isBlank()) {
            return null;
        }
        return header;
    }

    private String extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
