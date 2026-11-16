package com.example.crud.monitoring;

import java.time.Instant;

import com.example.crud.security.JwtProperties;

import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Reports as {@code jwtSigning} under {@code /actuator/health}. Signs a short-lived token and decodes it again with
 * the same encoder and decoder the application uses. DOWN means no client can log in or call the API.
 */
@Component
public class JwtSigningHealthIndicator extends AbstractHealthIndicator {

	private final JwtEncoder encoder;

	private final JwtDecoder decoder;

	private final JwtProperties properties;

	public JwtSigningHealthIndicator(JwtEncoder encoder, JwtDecoder decoder, JwtProperties properties) {
		super("JWT signing health check failed");
		this.encoder = encoder;
		this.decoder = decoder;
		this.properties = properties;
	}

	@Override
	protected void doHealthCheck(Health.Builder builder) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(properties.issuer())
			.subject("health-check")
			.issuedAt(now)
			.expiresAt(now.plusSeconds(30))
			.build();
		String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
			.getTokenValue();
		Jwt decoded = decoder.decode(token);
		builder.up().withDetail("algorithm", MacAlgorithm.HS256.getName()).withDetail("issuer", decoded.getClaimAsString("iss"));
	}

}
