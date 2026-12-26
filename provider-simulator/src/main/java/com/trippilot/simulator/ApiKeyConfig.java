package com.trippilot.simulator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Provider calls and control panel calls each need their own key. */
@Configuration
class ApiKeyConfig implements WebMvcConfigurer {

    private final String apiKey;
    private final String adminKey;

    ApiKeyConfig(@Value("${simulator.api-key}") String apiKey,
            @Value("${simulator.admin-key}") String adminKey) {
        this.apiKey = apiKey;
        this.adminKey = adminKey;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new KeyInterceptor("X-Api-Key", apiKey)).addPathPatterns("/v1/**");
        registry.addInterceptor(new KeyInterceptor("X-Admin-Key", adminKey)).addPathPatterns("/admin/**");
    }

    private record KeyInterceptor(String header, String expected) implements HandlerInterceptor {

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            String actual = request.getHeader(header);
            if (actual == null || !MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8))) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API key");
            }
            return true;
        }
    }
}
