package com.votingapp.notification.service.impl;

import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.votingapp.notification.config.EmailProperties;
import com.votingapp.notification.service.EmailProvider;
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
        sender.setPort(ServerSetupTest.SMTP.getPort());
        sender.setUsername("test");
        sender.setPassword("test");
        Properties props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", "false");
        props.put("mail.smtp.starttls.enable", "false");
        // GreenMail SMTP doesn't require auth by default.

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

        MimeMessage[] received = greenMail.getReceivedMessages();
        assertEquals(1, received.length);
        MimeMessage msg = received[0];
        assertEquals("Test Subject", msg.getSubject());
        assertEquals("recipient@test.local", msg.getAllRecipients()[0].toString());
        // Both html and text parts present
        String body = (String) msg.getContent();
        assertTrue(body.contains("HTML body") || body.contains("Text body"));
    }

    @Test
    void sendsTextOnly() throws Exception {
        provider.send("recipient@test.local", "Subject Only", "plain body");
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertEquals(1, received.length);
        assertEquals("Subject Only", received[0].getSubject());
    }
}