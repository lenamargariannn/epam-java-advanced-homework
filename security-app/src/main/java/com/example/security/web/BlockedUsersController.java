package com.example.security.web;

import com.example.security.bruteforce.BlockedUser;
import com.example.security.bruteforce.LoginAttemptService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lists emails blocked by the brute-force protection. Under /admin, so it needs VIEW_ADMIN. */
@RestController
public class BlockedUsersController {

	private final LoginAttemptService loginAttempts;

	public BlockedUsersController(LoginAttemptService loginAttempts) {
		this.loginAttempts = loginAttempts;
	}

	@GetMapping("/admin/blocked-users")
	public List<BlockedUser> blockedUsers() {
		return loginAttempts.blockedUsers();
	}
}
