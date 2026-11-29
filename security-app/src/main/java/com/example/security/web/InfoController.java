package com.example.security.web;

import java.lang.management.ManagementFactory;
import java.security.Principal;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The three endpoints from the task. Who may call each one is set in {@code SecurityConfig}. */
@RestController
public class InfoController {

	/** Needs VIEW_INFO. */
	@GetMapping("/info")
	public InfoResponse info(Principal principal) {
		Runtime runtime = Runtime.getRuntime();
		return new InfoResponse(
				"MVC application",
				principal.getName(),
				Duration.ofMillis(ManagementFactory.getRuntimeMXBean().getUptime()).toSeconds(),
				Runtime.version().toString(),
				runtime.availableProcessors(),
				(runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024),
				ThreadLocalRandom.current().nextInt(1, 101));
	}

	/** Open to everyone. */
	@GetMapping("/about")
	public AboutResponse about() {
		return new AboutResponse("security-app",
				"Module 4 homework: Spring Security with users and permissions stored in PostgreSQL");
	}

	/** Needs VIEW_ADMIN. */
	@GetMapping("/admin")
	public AdminResponse admin(Principal principal) {
		return new AdminResponse("Admin area", principal.getName());
	}

	public record InfoResponse(String application, String user, long uptimeSeconds, String javaVersion,
			int availableProcessors, long usedMemoryMb, int randomNumber) {
	}

	public record AboutResponse(String application, String description) {
	}

	public record AdminResponse(String message, String user) {
	}
}
