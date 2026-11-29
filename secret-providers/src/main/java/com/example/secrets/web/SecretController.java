package com.example.secrets.web;

import com.example.secrets.secret.SecretProperties;
import com.example.secrets.secret.SecretService;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Opening a link takes two steps: GET shows a "Reveal" button and POST reveals and deletes the secret. Chat apps and
 * mail scanners fetch links with GET to build previews; if GET deleted the secret, a preview bot would use it up
 * before the recipient saw it.
 */
@Controller
public class SecretController {

	private final SecretService secrets;
	private final SecretProperties properties;

	public SecretController(SecretService secrets, SecretProperties properties) {
		this.secrets = secrets;
		this.properties = properties;
	}

	@GetMapping("/")
	public String form(Model model) {
		model.addAttribute("maxLength", properties.maxLength());
		return "new-secret";
	}

	@PostMapping("/secrets")
	public String create(@RequestParam(defaultValue = "") String text, Principal principal, Model model,
			RedirectAttributes redirect) {
		if (text.isBlank() || text.length() > properties.maxLength()) {
			model.addAttribute("maxLength", properties.maxLength());
			model.addAttribute("error", text.isBlank()
					? "Enter a secret."
					: "The secret is longer than " + properties.maxLength() + " characters.");
			return "new-secret";
		}
		String token = secrets.create(text, principal.getName());
		String link = ServletUriComponentsBuilder.fromCurrentContextPath().path("/secrets/{token}")
				.buildAndExpand(token).toUriString();
		// A flash attribute, so the link is not in the URL of the page that shows it.
		redirect.addFlashAttribute("link", link);
		redirect.addFlashAttribute("expiresIn", properties.timeToLive().toDays() + " days");
		return "redirect:/secrets/created";
	}

	@GetMapping("/secrets/created")
	public String created(Model model) {
		return model.containsAttribute("link") ? "created" : "redirect:/";
	}

	@GetMapping("/secrets/{token}")
	public String confirm(@PathVariable String token, Model model, HttpServletResponse response) {
		if (!secrets.isAvailable(token)) {
			return gone(response);
		}
		model.addAttribute("token", token);
		return "reveal";
	}

	@PostMapping("/secrets/{token}")
	public String reveal(@PathVariable String token, Principal principal, Model model, HttpServletResponse response) {
		Optional<String> secret = secrets.take(token, principal.getName());
		if (secret.isEmpty()) {
			return gone(response);
		}
		model.addAttribute("secret", secret.get());
		return "secret";
	}

	private static String gone(HttpServletResponse response) {
		response.setStatus(HttpServletResponse.SC_NOT_FOUND);
		return "gone";
	}
}
