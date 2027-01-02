
package com.trippilot.config;

import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.trippilot.common.store.SharedStore;
import com.trippilot.user.service.Admins;

import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties(RateLimits.class)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, SharedStore store, RateLimits limits,
            Clock clock, JsonMapper json) throws Exception {

        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter jwtAuthenticationConverter =
                new JwtAuthenticationConverter();

        jwtAuthenticationConverter.setJwtGrantedAuthoritiesConverter(
                authoritiesConverter
        );

        http
            .cors(Customizer.withDefaults())
            // Every change needs a token in a header, which other sites cannot send. The login cookie is "SameSite".
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session
                    .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/api/v1/auth/register/**", "/api/v1/auth/login",
                            "/api/v1/auth/refresh", "/api/v1/auth/logout", "/api/v1/auth/password/*",
                            "/actuator/health/**",
                            "/api/v1/webhooks/**",
                            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                    // Visitors can look around and plan. Only saving needs an account. Limited per address.
                    .requestMatchers(HttpMethod.GET, "/api/v1/status", "/api/v1/support", "/api/v1/destinations/**",
                            "/api/v1/planning/status", "/api/v1/planning/guest-plans/*",
                            "/api/v1/planning/guest-plans/*/options", "/api/v1/planning/guest-plans/*/places").permitAll()
                    .requestMatchers(HttpMethod.PUT, "/api/v1/planning/guest-plans/*/choices").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/support/messages", "/api/v1/support/errors",
                            "/api/v1/planning/guest-plans",
                            "/api/v1/destinations/photos").permitAll()
                    // The numbers of this server are for those who look after it.
                    .requestMatchers("/api/v1/admin/**", "/actuator/**").hasRole(Admins.ROLE)
                    .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(jwt -> jwt
                            .jwtAuthenticationConverter(jwtAuthenticationConverter)
                    )
            )
            .addFilterAfter(new RateLimitFilter(store, limits, clock, json),
                    AnonymousAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${trippilot.allowed-origins}") List<String> allowedOrigins) {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(allowedOrigins);

        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "DELETE", "OPTIONS")
        );

        configuration.setAllowedHeaders(
                List.of("Authorization", "Content-Type", "Idempotency-Key")
        );

        // For the login cookie
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
