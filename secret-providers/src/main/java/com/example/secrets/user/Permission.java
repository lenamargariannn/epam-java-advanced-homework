package com.example.secrets.user;

import org.springframework.security.core.GrantedAuthority;

/** The only permission in this application. Creating and opening secrets both need it. */
public enum Permission implements GrantedAuthority {
	STANDARD;

	@Override
	public String getAuthority() {
		return name();
	}
}
