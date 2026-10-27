package com.votingapp.notification.service.impl;

import com.votingapp.notification.config.EmailProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ThymeleafTemplateRendererTest {

    private ThymeleafTemplateRenderer renderer;

    @BeforeEach
    void setUp() {
        EmailProperties props = new EmailProperties(
                EmailProperties.Provider.SMTP,
                "noreply@test.local", "Test App",
                "reply@test.local", "http://localhost:3000",
                "support@test.local", "Test App"
        );
        renderer = new ThymeleafTemplateRenderer(props);
        renderer.configure();
    }

    @Test
    void rendersOtpTemplateWithSubject() {
        var result = renderer.render("otp-email",
                Map.of("otp", "123456", "expiryMinutes", "5"));
        assertEquals("Your verification code", result.subject());
        assertTrue(result.html().contains("123456"));
        assertTrue(result.text().contains("123456"));
        assertFalse(result.html().contains("<!-- subject:"),
                "subject marker should not appear in output");
    }

    @Test
    void rendersIdentityTemplateWithDemoDisclaimer() {
        var result = renderer.render("identity-issued", Map.of(
                "fullName", "Ada Nwosu",
                "appIdentityNumber", "AIN-ABCDE12345",
                "verificationUrl", "http://localhost:3000/verify?token=abc",
                "expiryHours", "24"
        ));
        assertTrue(result.html().contains("AIN-ABCDE12345"));
        assertTrue(result.html().contains("Ada Nwosu"));

        // Print the actual rendered HTML with whitespace normalized so
        // we can diagnose exactly what the template produces.
        String normalized = result.html().toLowerCase().replaceAll("\\s+", " ");
        System.out.println("=== NORMALIZED RENDERED HTML ===");
        System.out.println(normalized);
        System.out.println("=== END ===");

        assertTrue(normalized.contains("personal/demo project"),
                "HTML must contain 'personal/demo project'. Actual: " + normalized);
        assertTrue(normalized.contains("nigerian national identification"),
                "HTML must reference NIN. Actual: " + normalized);
        assertTrue(normalized.contains("inec"),
                "HTML must reference INEC. Actual: " + normalized);
    }

    @Test
    void subjectExtractedFromMarker() {
        var result = renderer.render("recovery-alert", Map.of(
                "requestedAt", "2027-01-01",
                "recoveryId", "abc-123",
                "coolingOffHours", "24"
        ));
        assertEquals("Account recovery requested", result.subject());
    }
}