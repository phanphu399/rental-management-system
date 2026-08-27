package com.rental.notification.email;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;

/**
 * Manual email sending (landlord-only). Allows the landlord to send ad-hoc
 * emails to tenants or any address. All emails are fire-and-forget (async)
 * and rate-limited per landlord.
 */
@RestController
@RequestMapping("/api/v1")
public class EmailController {

    private final EmailService emailService;
    private final EmailRateLimiter emailRateLimiter;

    public EmailController(EmailService emailService, EmailRateLimiter emailRateLimiter) {
        this.emailService = emailService;
        this.emailRateLimiter = emailRateLimiter;
    }

    public record SendEmailRequest(
            @NotBlank @Email String to,
            @NotBlank String subject,
            @NotBlank String body
    ) {
    }

    @PostMapping("/emails/send")
    @PreAuthorize("hasRole('LANDLORD')")
    public void send(@CurrentUserParameter CurrentUser caller, @Valid @RequestBody SendEmailRequest request) {
        if (!emailRateLimiter.tryAcquire(caller.id())) {
            throw new EmailRateLimitExceededException();
        }
        emailService.sendGeneric(new EmailGeneric(
                request.subject(),
                request.body(),
                "",
                request.to()));
    }
}