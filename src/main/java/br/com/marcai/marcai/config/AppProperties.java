package br.com.marcai.marcai.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Lê o bloco "app:" do application.yml. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, List<String> corsOrigins, String baseUrl, Stripe stripe, Mail mail) {

    public record Jwt(String secret, long ttlMinutes) {}

    public record Stripe(String secretKey, String priceId, String webhookSecret) {}

    public record Mail(String apiKey, String from) {}
}
