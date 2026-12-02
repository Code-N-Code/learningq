package com.codencode.learningq.config;

import java.util.List;

import com.codencode.learningq.security.SecurityProblemHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CorsProperties.class)
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityProblemHandler problems,
                                           UrlBasedCorsConfigurationSource corsConfigurationSource) throws Exception {
        return http
                // Spring's CorsFilter handles valid preflights before CSRF/auth.
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/signup").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/verify-email").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/resend-verification").permitAll()
                        .anyRequest().denyAll())
                .csrf(Customizer.withDefaults())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .build();
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/auth/csrf", websiteCors("GET", properties));
        source.registerCorsConfiguration("/api/v1/auth/signup", websiteCors("POST", properties));
        source.registerCorsConfiguration("/api/v1/auth/verify-email", websiteCors("POST", properties));
        source.registerCorsConfiguration("/api/v1/auth/resend-verification", websiteCors("POST", properties));
        return source;
    }

    private static CorsConfiguration websiteCors(String method, CorsProperties properties) {
        var cors = new CorsConfiguration();
        // This is the calling website's origin, not the API's own hostname.
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of(method));
        cors.setAllowedHeaders(List.of("Content-Type", "Accept", "X-CSRF-TOKEN"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(600L);
        return cors;
    }
}
