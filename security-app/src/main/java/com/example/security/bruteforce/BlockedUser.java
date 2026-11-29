package com.example.security.bruteforce;

import java.time.Instant;

public record BlockedUser(String email, int failedAttempts, Instant blockedUntil) {
}
