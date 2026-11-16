package com.example.crud.security;

import java.time.Instant;
import java.util.List;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Issues signed JWTs whose {@code roles} claim carries the user's roles without the {@code ROLE_} prefix. */
@Service
public class TokenService {

	static final String ROLES_CLAIM = "roles";

	private final JwtEncoder encoder;

	private final JwtProperties properties;

	private final Counter issuedTokens;

	public TokenService(JwtEncoder encoder, JwtProperties properties, MeterRegistry meterRegistry) {
		this.encoder = encoder;
		this.properties = properties;
		this.issuedTokens = Counter.builder("auth.tokens.issued")
			.description("Number of JWT access tokens issued")
			.register(meterRegistry);
	}

	public TokenResponse issue(Authentication authentication) {
		Instant now = Instant.now();
		List<String> roles = authentication.getAuthorities()
			.stream()
			.map(GrantedAuthority::getAuthority)
			.filter(authority -> authority.startsWith("ROLE_"))
			.map(authority -> authority.substring("ROLE_".length()))
			.toList();
		JwtClaimsSet claims = JwtClaimsSet.builder()
			.issuer(properties.issuer())
			.subject(authentication.getName())
			.issuedAt(now)
			.expiresAt(now.plus(properties.ttl()))
			.claim(ROLES_CLAIM, roles)
			.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		issuedTokens.increment();
		return new TokenResponse(token, "Bearer", properties.ttl().toSeconds());
	}

}
