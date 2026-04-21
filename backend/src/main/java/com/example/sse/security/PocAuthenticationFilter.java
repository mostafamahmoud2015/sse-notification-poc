package com.example.sse.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/**
 * POC: no real JWT required. Exposes the same {@link Jwt} principal controllers expect, with {@code sub=1}.
 */
public class PocAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        Instant now = Instant.now();
        Map<String, Object> headers = Map.of("alg", "HS256");
        Map<String, Object> claims = Map.of("sub", "1");
        Jwt jwt = new Jwt("poc", now, now.plus(1, ChronoUnit.HOURS), headers, claims);
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        filterChain.doFilter(request, response);
    }
}
