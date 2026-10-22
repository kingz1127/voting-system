package com.votingapp.notification.service.impl;

import com.votingapp.notification.service.SmsProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * No-op SMS provider. Logs the attempt (masked) and throws SmsDeliveryException
 * so the notification log records a FAILED status. No real SMS is ever sent.
 *
 * A real SMS provider (Twilio, Africa's Talking, Termii) would be added via
 * a bean that is selected when `app.sms.provider=<name>` is set. Not in scope
 * for Batch 8.2.
 */
@Component
public class NoOpSmsProvider implements SmsProvider {

    private static final Logger log = LoggerFactory.getLogger(NoOpSmsProvider.class);

    @Override
    public void send(String to, String message) {
        log.warn("[SMS-NOOP] to={} (SMS sending not configured)",
                maskPhone(to));
        throw new SmsDeliveryException("SMS provider not configured", null);
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 4) return "***";
        return "***" + phone.substring(phone.length() - 4);
    }
}