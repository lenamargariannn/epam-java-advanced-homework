package com.example.crud.security;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * JWT settings ({@code app.jwt.*}).
 *
 * @param secret HMAC-SHA256 key, at least 32 characters (256 bits)
 * @param issuer value of the {@code iss} claim; tokens with another issuer are rejected
 * @param ttl how long an issued token stays valid
 */
@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(@NotBlank @Size(min = 32) String secret, @NotBlank String issuer, @NotNull Duration ttl) {
}
