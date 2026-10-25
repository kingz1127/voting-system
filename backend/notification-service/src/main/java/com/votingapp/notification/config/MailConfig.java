package com.votingapp.notification.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Registers EmailProperties. JavaMailSender itself is auto-configured by
 * Spring Boot from spring.mail.*; do not define a second sender bean here.
 */
@Configuration
@EnableConfigurationProperties(EmailProperties.class)
public class MailConfig {
}
