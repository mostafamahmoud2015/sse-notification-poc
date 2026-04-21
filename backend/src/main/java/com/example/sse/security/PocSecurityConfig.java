package com.example.sse.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * POC profile: skip OAuth2 resource server and HS256; every request is treated as user id {@code 1}.
 * Disable for real deployments (use profile {@code prod} or {@code !poc} only).
 */
@Configuration
@EnableWebSecurity
@Profile("poc")
public class PocSecurityConfig {

    @Bean
    SecurityFilterChain pocSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .addFilterBefore(new PocAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
