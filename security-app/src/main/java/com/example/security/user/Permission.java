package com.example.security.user;

import org.springframework.security.core.GrantedAuthority;

/** Permissions granted to users. The name is the Spring Security authority, used as {@code hasAuthority("VIEW_INFO")}. */
public enum Permission implements GrantedAuthority {
	VIEW_INFO,
	VIEW_ADMIN;

	@Override
	public String getAuthority() {
		return name();
	}
}
