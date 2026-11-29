package com.example.security.web;

import com.example.security.bruteforce.EmailBlockedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import com.example.security.user.Permission;
import java.security.Principal;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.WebAttributes;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The login, logout and home pages. Spring Security handles POST /login and POST /logout itself. */
@Controller
public class PageController {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

	@GetMapping("/login")
	public String login(HttpServletRequest request, HttpSession session, Model model, Principal principal) {
		if (principal != null) {
			return "redirect:/";
		}
		// Spring Security keeps the last failure in the session and redirects to /login?error.
		boolean failed = request.getParameterMap().containsKey("error");
		Object failure = failed ? session.getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION) : null;
		if (failure instanceof EmailBlockedException blocked) {
			model.addAttribute("blockedUntil", TIME.format(blocked.getBlockedUntil()));
		}
		else if (failure instanceof AuthenticationException) {
			model.addAttribute("badCredentials", true);
		}
		return "login";
	}

	@GetMapping("/logout")
	public String logout(Principal principal, Model model) {
		model.addAttribute("email", principal.getName());
		return "logout";
	}

	@GetMapping("/")
	public String home(Authentication authentication, Model model) {
		model.addAttribute("email", authentication.getName());
		// Spring Security 7 also adds a FACTOR_PASSWORD authority after a password login; show only permissions.
		Set<String> known = Arrays.stream(Permission.values()).map(Permission::getAuthority).collect(Collectors.toSet());
		model.addAttribute("permissions", authentication.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority).filter(known::contains).sorted().toList());
		return "home";
	}
}
