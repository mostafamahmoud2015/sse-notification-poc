package com.example.sse.security;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * Ensures the SSE query-parameter bridge runs before Spring Security so {@code Authorization} is visible to JWT processing.
 */
@Configuration
public class SseAuthBridgeConfig {

    @Bean
    AccessTokenQueryParameterBearerFilter accessTokenQueryParameterBearerFilter() {
        return new AccessTokenQueryParameterBearerFilter();
    }

    @Bean
    FilterRegistrationBean<AccessTokenQueryParameterBearerFilter> accessTokenQueryParameterBearerFilterRegistration(
            AccessTokenQueryParameterBearerFilter filter
    ) {
        FilterRegistrationBean<AccessTokenQueryParameterBearerFilter> bean = new FilterRegistrationBean<>(filter);
        bean.setOrder(Ordered.HIGHEST_PRECEDENCE + 5);
        bean.addUrlPatterns(AccessTokenQueryParameterBearerFilter.SSE_PATH);
        return bean;
    }
}
