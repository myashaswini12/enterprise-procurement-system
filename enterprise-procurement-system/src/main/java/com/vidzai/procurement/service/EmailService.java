package com.vidzai.procurement.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends one email. Runs in the background (@Async) so the screen is never slowed down,
 * and a mail problem can never break an approval or an order.
 *
 * procurement.mail.enabled=false -> the email is only printed in the Console and saved in the Audit log.
 * procurement.mail.enabled=true  -> a real email is sent through the SMTP server in application.properties.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;   // only exists when spring.mail.host is set
    private final AuditService audit;

    @Value("${procurement.mail.enabled:false}")
    private boolean enabled;

    @Value("${procurement.mail.from:procurement@company.com}")
    private String from;

    public EmailService(ObjectProvider<JavaMailSender> mailSender, AuditService audit) {
        this.mailSender = mailSender;
        this.audit = audit;
    }

    @Async
    public void send(String to, String subject, String body) {
        if (to == null || to.isBlank()) return;

        JavaMailSender sender = mailSender.getIfAvailable();
        if (enabled && sender != null) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom(from);
                message.setTo(to);
                message.setSubject(subject);
                message.setText(body);
                sender.send(message);
                audit.log("EMAIL_SENT", "Email", null, to + " | " + subject);
            } catch (Exception e) {
                log.warn("Email to {} failed: {}", to, e.getMessage());
                audit.log("EMAIL_FAILED", "Email", null, to + " | " + subject);
            }
        } else {
            log.info("EMAIL (simulated) to {} | {}\n{}", to, subject, body);
            audit.log("EMAIL_SIMULATED", "Email", null, to + " | " + subject);
        }
    }
}
