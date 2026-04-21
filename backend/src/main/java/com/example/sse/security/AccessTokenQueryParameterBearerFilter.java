package com.example.sse.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Native {@code EventSource} cannot set the {@code Authorization} header. Many SPAs use Bearer JWTs
 * for APIs, so this filter bridges {@code ?access_token=} into a synthetic Bearer header for the
 * SSE endpoint only. Tradeoff: tokens may appear in access logs — prefer sticky sessions + cookie
 * auth at the gateway when possible, or terminate TLS at infrastructure that strips query strings
 * from logs.
 */
public class AccessTokenQueryParameterBearerFilter extends OncePerRequestFilter {

    public static final String SSE_PATH = "/api/notifications/stream";

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        // Use servletPath so application context-path prefixes do not break matching.
        if (!SSE_PATH.equals(request.getServletPath())) {
            filterChain.doFilter(request, response);
            return;
        }
        String q = request.getParameter("access_token");
        if (!StringUtils.hasText(q) || StringUtils.hasText(request.getHeader("Authorization"))) {
            filterChain.doFilter(request, response);
            return;
        }
        String bearer = "Bearer " + q;
        HttpServletRequestWrapper wrapped = new HttpServletRequestWrapper(request) {
            @Override
            public String getHeader(String name) {
                if ("Authorization".equalsIgnoreCase(name)) {
                    return bearer;
                }
                return super.getHeader(name);
            }
        };
        filterChain.doFilter(wrapped, response);
    }
}
