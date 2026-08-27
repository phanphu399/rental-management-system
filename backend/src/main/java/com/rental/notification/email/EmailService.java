package com.rental.notification.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import jakarta.mail.internet.MimeMessage;

/**
 * Sends transactional emails. All send methods are fire-and-forget (@Async):
 * a failure is logged but never propagated to the caller, so the main
 * transaction (DB notification + business action) is never rolled back due
 * to an email outage.
 *
 * <p>The mail sender is optional: when SMTP is not configured (no
 * {@code spring.mail.host}, e.g. in tests or local non-mail deployments)
 * sends are logged as skipped instead of failing the application context.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final TemplateEngine mailTemplateEngine;

    @Value("${app.mail.from-address:}")
    private String fromAddress;

    @Value("${app.mail.enabled:false}")
    private boolean enabled;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider, TemplateEngine mailTemplateEngine) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailTemplateEngine = mailTemplateEngine;
    }

    @Async
    public void sendMaintenanceCreated(EmailMaintenanceCreated data) {
        if (!enabled || data.recipientEmail() == null) return;
        String html = mailTemplateEngine.process("email/maintenance-created", buildContext(data));
        sendHtml(data.recipientEmail(), "Yêu cầu bảo trì mới #" + data.requestId(), html);
    }

    @Async
    public void sendMaintenanceStatusChanged(EmailMaintenanceStatusChanged data) {
        if (!enabled || data.recipientEmail() == null) return;
        String html = mailTemplateEngine.process("email/maintenance-status-changed", buildContext(data));
        sendHtml(data.recipientEmail(), "Cập nhật bảo trì #" + data.requestId(), html);
    }

    @Async
    public void sendGeneric(EmailGeneric data) {
        if (!enabled || data.recipientEmail() == null) return;
        String html = mailTemplateEngine.process("email/generic", buildContext(data));
        sendHtml(data.recipientEmail(), data.subject(), html);
    }

    private Context buildContext(Object data) {
        Context ctx = new Context();
        ctx.setVariable("data", data);
        return ctx;
    }

    private void sendHtml(String to, String subject, String html) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("Email to {} not sent: JavaMailSender is unavailable (set spring.mail.host and app.mail.enabled=true)", to);
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Email sent to {} : {}", to, subject);
        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage(), e);
        }
    }
}
