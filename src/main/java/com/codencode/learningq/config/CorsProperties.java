package com.codencode.learningq.config;

import java.net.URI;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.cors")
public record CorsProperties(List<String> allowedOrigins) {
    public CorsProperties {
        if (allowedOrigins == null || allowedOrigins.isEmpty()) {
            throw new IllegalArgumentException("At least one explicit CORS origin is required");
        }
        for (String origin : allowedOrigins) {
            requireOrigin(origin);
        }
        allowedOrigins = List.copyOf(allowedOrigins);
    }

    private static void requireOrigin(String value) {
        try {
            URI origin = URI.create(value);
            if (("https".equalsIgnoreCase(origin.getScheme()) || "http".equalsIgnoreCase(origin.getScheme()))
                    && origin.getHost() != null && !value.contains("*")
                    && origin.getRawUserInfo() == null && origin.getRawPath().isEmpty()
                    && origin.getRawQuery() == null && origin.getRawFragment() == null
                    && (origin.getPort() == -1 || (origin.getPort() > 0 && origin.getPort() <= 65535))) {
                return;
            }
        } catch (IllegalArgumentException | NullPointerException ignored) {
            // Report only the configuration rule, never echo the supplied value.
        }
        throw new IllegalArgumentException("CORS origins must be explicit HTTP(S) origins without "
                + "wildcards, credentials, paths, trailing slashes, queries or fragments");
    }
}
