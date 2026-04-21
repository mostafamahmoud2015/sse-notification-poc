package com.example.sse.config;

import org.springframework.context.annotation.Configuration;

/**
 * CORS is handled entirely by the API Gateway (gateway/application.yml globalcors).
 * Having CORS on the backend AND the gateway produces duplicate Access-Control-Allow-Origin
 * headers. Browsers accept duplicates for XHR but silently reject them for EventSource (SSE).
 */
@Configuration
public class WebCorsConfig {
}
