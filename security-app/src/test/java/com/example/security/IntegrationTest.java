package com.example.security;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base class for tests that run the whole application against PostgreSQL 17. Zonky's embedded-postgres starts the real
 * PostgreSQL binary in a temporary directory, so the tests need no Docker and no installed database. All subclasses
 * share one Spring context and one database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Import(IntegrationTest.TestClock.class)
public abstract class IntegrationTest {

	protected static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

	private static final EmbeddedPostgres POSTGRES;

	static {
		try {
			POSTGRES = EmbeddedPostgres.start();
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@DynamicPropertySource
	static void database(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl("postgres", "postgres"));
		registry.add("spring.datasource.username", () -> "postgres");
		registry.add("spring.datasource.password", () -> "");
	}

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected MutableClock clock;

	@Autowired
	protected JdbcClient jdbc;

	@BeforeEach
	void resetClockAndLoginAttempts() {
		clock.set(START);
		jdbc.sql("DELETE FROM login_attempt").update();
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class TestClock {

		@Bean
		@Primary
		MutableClock mutableClock() {
			return new MutableClock(START);
		}
	}

	/** The demo users from application-demo.yml. */
	protected static final String INFO_USER = "info@example.com";
	protected static final String INFO_PASSWORD = "info-pass-123";
	protected static final String ADMIN_USER = "admin@example.com";
	protected static final String ADMIN_PASSWORD = "admin-pass-123";
	protected static final String BOTH_USER = "both@example.com";
	protected static final String BOTH_PASSWORD = "both-pass-123";
}
