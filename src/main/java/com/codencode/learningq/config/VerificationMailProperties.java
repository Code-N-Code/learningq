package com.codencode.learningq.config;

import java.net.URI;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record VerificationMailProperties(URI linksBaseUrl, Mail mail) {
    public VerificationMailProperties {
        if (linksBaseUrl == null || !"https".equalsIgnoreCase(linksBaseUrl.getScheme())
                || linksBaseUrl.getHost() == null || linksBaseUrl.getRawUserInfo() != null
                || linksBaseUrl.getRawQuery() != null || linksBaseUrl.getRawFragment() != null
                || !(linksBaseUrl.getRawPath().isEmpty() || linksBaseUrl.getRawPath().equals("/"))) {
            throw new IllegalArgumentException("Links base URL must be an HTTPS origin without a path, query or fragment");
        }
        if (mail == null) throw new IllegalArgumentException("Mail sender configuration is required");
    }

    public record Mail(String from, String senderName) {
        public Mail {
            if (from == null || from.isBlank() || from.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("A valid mail sender address is required");
            }
            try {
                InternetAddress address = new InternetAddress(from, true);
                address.validate();
                if (address.getPersonal() != null || !from.equals(address.getAddress())) {
                    throw new AddressException();
                }
            } catch (AddressException exception) {
                throw new IllegalArgumentException("A single mail sender address without a display name is required");
            }
            if (senderName == null || senderName.isBlank() || senderName.length() > 120
                    || senderName.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("A valid sender display name is required");
            }
        }
    }
}
