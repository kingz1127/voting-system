package com.votingapp.notification.service.impl;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.votingapp.notification.config.EmailProperties;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class SmtpEmailProviderTest {

    @RegisterExtension
    static GreenMailExtension greenMail =
            new GreenMailExtension(ServerSetupTest.SMTP);

    private SmtpEmailProvider provider;

    @BeforeEach
    void setUp() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost("localhost");
        // Actual bound port — GreenMail may bind to a different port if
        // 3025 is occupied.
        sender.setPort(greenMail.getSmtp().getPort());
        // Do NOT set username/password. ServerSetupTest.SMTP does not
        // require authentication, and setting bogus credentials causes
        // Jakarta Mail to attempt AUTH, which GreenMail rejects with
        // 535 5.7.8 Authentication credentials invalid.

        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", "false");
        props.put("mail.smtp.starttls.enable", "false");
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "5000");
        props.put("mail.smtp.writetimeout", "5000");

        EmailProperties emailProps = new EmailProperties(
                EmailProperties.Provider.SMTP,
                "noreply@test.local",
                "Test Sender",
                "reply@test.local",
                "http://localhost:3000",
                "support@test.local",
                "Test App"
        );
        provider = new SmtpEmailProvider(sender, emailProps);
    }

    @Test
    void sendsMultipartHtmlAndText() throws Exception {
        provider.sendHtml("recipient@test.local", "Test Subject",
                "<p>HTML body</p>", "Text body");

        assertTrue(greenMail.waitForIncomingEmail(2000, 1),
                "GreenMail did not receive the message within 2 seconds");

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertEquals(1, received.length);
        MimeMessage msg = received[0];
        assertEquals("Test Subject", msg.getSubject());
        assertEquals("recipient@test.local", msg.getAllRecipients()[0].toString());
    }

    @Test
    void sendsTextOnly() throws Exception {
        provider.send("recipient@test.local", "Subject Only", "plain body");

        assertTrue(greenMail.waitForIncomingEmail(2000, 1),
                "GreenMail did not receive the message within 2 seconds");

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertEquals(1, received.length);
        assertEquals("Subject Only", received[0].getSubject());
    }
}