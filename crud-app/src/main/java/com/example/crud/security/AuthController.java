package com.example.crud.security;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Token endpoint. The caller authenticates with HTTP Basic and receives a JWT to send as
 * {@code Authorization: Bearer <token>} on every other request.
 */
@RestController
public class AuthController {

	private final TokenService tokenService;

	public AuthController(TokenService tokenService) {
		this.tokenService = tokenService;
	}

	@PostMapping("/auth/token")
	public TokenResponse token(Authentication authentication) {
		return tokenService.issue(authentication);
	}

}
