package com.campus.grade.security;

import com.campus.grade.domain.Role;
import com.campus.grade.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecurityComponentsTest {

    @Test
    void passwordHashVerifiesCorrectPasswordOnly() {
        PasswordHasher hasher = new PasswordHasher();
        String encoded = hasher.hash("Student@123");
        assertTrue(encoded.startsWith("pbkdf2$210000$"));
        assertTrue(hasher.matches("Student@123", encoded));
        assertFalse(hasher.matches("Student@124", encoded));
        assertFalse(hasher.matches("Student@123", "not-a-valid-hash"));
    }

    @Test
    void signedTokenRoundTripAndTamperDetection() {
        TokenService service = new TokenService("0123456789abcdef0123456789abcdef-course-demo", 60);
        UserRepository.UserAccount account = new UserRepository.UserAccount(
                7L, "t1001", "hash", "陈志远", Role.TEACHER, 1L, true, LocalDateTime.now());
        TokenService.IssuedToken issued = service.issue(account);
        assertNotNull(issued.token());
        TokenService.TokenPayload payload = service.parse(issued.token()).orElseThrow();
        assertEquals(7L, payload.userId());
        assertEquals(Role.TEACHER, payload.role());

        String tampered = issued.token().substring(0, issued.token().length() - 1)
                + (issued.token().endsWith("A") ? "B" : "A");
        assertTrue(service.parse(tampered).isEmpty());
        assertTrue(service.parse("not-a-token").isEmpty());
        assertTrue(service.parse("").isEmpty());
    }

    @Test
    void rejectsWeakSigningSecret() {
        assertThrows(IllegalArgumentException.class, () -> new TokenService("too-short", 60));
    }

}
