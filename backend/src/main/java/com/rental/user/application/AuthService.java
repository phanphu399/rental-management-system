package com.rental.user.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.audit.AuditLogService;
import com.rental.common.error.InvalidCredentialsException;
import com.rental.common.error.InvalidRefreshTokenException;
import com.rental.common.error.EmailAlreadyExistsException;
import com.rental.security.PasswordPolicy;
import com.rental.security.jwt.JwtProperties;
import com.rental.security.jwt.JwtService;
import com.rental.security.rate.LoginAttemptService;
import com.rental.security.refresh.RefreshTokenService;
import com.rental.security.usercontext.CurrentUser;
import com.rental.user.api.AuthResponse;
import com.rental.user.api.LoginRequest;
import com.rental.user.api.MeResponse;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;
import com.rental.user.infrastructure.UserRepository;

/**
 * Authentication use cases. All login failures (unknown email, wrong password,
 * locked/disabled account) surface as the same {@link InvalidCredentialsException}
 * so the client cannot enumerate accounts.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptService loginAttemptService;
    private final PasswordPolicy passwordPolicy;
    private final AuditLogService auditLogService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
            JwtProperties jwtProperties, RefreshTokenService refreshTokenService,
            LoginAttemptService loginAttemptService, PasswordPolicy passwordPolicy, AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.refreshTokenService = refreshTokenService;
        this.loginAttemptService = loginAttemptService;
        this.passwordPolicy = passwordPolicy;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = User.normalizeEmail(request.email());
        if (loginAttemptService.isLocked(email)) {
            throw new InvalidCredentialsException();
        }
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !user.isActive()
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(email);
            throw new InvalidCredentialsException();
        }
        loginAttemptService.recordSuccess(email);
        return issuePair(user, refreshTokenService.createForUser(user.getId()));
    }

    @Transactional
    public AuthResponse refresh(String rawToken) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawToken);
        User user = userRepository.findById(rotation.userId())
                .filter(User::isActive)
                .orElseThrow(InvalidRefreshTokenException::new);
        return issuePair(user, rotation.refreshToken());
    }

    @Transactional
    public void logout(String rawToken) {
        refreshTokenService.revoke(rawToken);
    }

    @Transactional(readOnly = true)
    public MeResponse me(CurrentUser currentUser) {
        User user = userRepository.findById(currentUser.id())
                .filter(User::isActive)
                .orElseThrow(InvalidCredentialsException::new);
        return new MeResponse(user.getId(), user.getEmail(), user.getRole());
    }

    /**
     * Creates a user account with an encoded password. Emails are normalized and
     * checked for uniqueness; the password policy is enforced. Audits PASSWORD_SET.
     */
    @Transactional
    public User createUser(String email, String password, Role role, Long actorUserId) {
        String normalized = User.normalizeEmail(email);
        if (userRepository.existsByEmail(normalized)) {
            throw new EmailAlreadyExistsException();
        }
        passwordPolicy.validate(password);
        User user = userRepository.save(new User(normalized, passwordEncoder.encode(password), role));
        auditLogService.record(actorUserId, "PASSWORD_SET", "user", user.getId(), null, null);
        return user;
    }

    private AuthResponse issuePair(User user, String refreshToken) {
        String accessToken = jwtService.issueAccessToken(user.getId(), user.getRole());
        return new AuthResponse(accessToken, refreshToken, "Bearer",
                jwtProperties.getAccessTtl().toSeconds(),
                new MeResponse(user.getId(), user.getEmail(), user.getRole()));
    }
}
