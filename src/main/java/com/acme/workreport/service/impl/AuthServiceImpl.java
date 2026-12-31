package com.acme.workreport.service.impl;

import com.acme.workreport.domain.Role;
import com.acme.workreport.domain.UserAccount;
import com.acme.workreport.dto.ChangePasswordRequest;
import com.acme.workreport.dto.LoginRequest;
import com.acme.workreport.dto.LoginResponse;
import com.acme.workreport.dto.MeResponse;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.repository.UserAccountRepository;
import com.acme.workreport.security.JwtService;
import com.acme.workreport.security.LoginAttemptLimiter;
import com.acme.workreport.security.PasswordPolicy;
import com.acme.workreport.service.AuthService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptLimiter limiter;

    private String dummyHash;

    @PostConstruct
    void init() {
        // Compared against when the email is unknown, so response time does not reveal which emails exist.
        dummyHash = passwordEncoder.encode("not-a-real-password-0");
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        limiter.checkAllowed(email);

        Optional<UserAccount> found = accounts.findByEmailIgnoreCase(email);
        String hash = found.map(UserAccount::getPasswordHash).orElse(dummyHash);
        boolean passwordOk = passwordEncoder.matches(request.password(), hash);

        if (found.isEmpty() || !passwordOk || !usable(found.get())
                || (request.role() != null && found.get().getRole() != request.role())) {
            limiter.recordFailure(email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Incorrect email or password.");
        }
        limiter.reset(email);
        UserAccount account = found.get();
        JwtService.IssuedToken token = jwtService.issue(account);
        return new LoginResponse(token.token(), token.expiresAt(), account.getRole(), displayName(account),
                account.getEmail(), account.isMustChangePassword());
    }

    @Override
    public MeResponse me(UserAccount account) {
        return new MeResponse(account.getEmail(), displayName(account), account.getRole(), account.isMustChangePassword());
    }

    @Override
    @Transactional
    public void changePassword(UserAccount account, ChangePasswordRequest request) {
        UserAccount managed = accounts.findById(account.getId()).orElseThrow();
        if (!passwordEncoder.matches(request.currentPassword(), managed.getPasswordHash())) {
            throw ApiException.badRequest("INVALID_CURRENT_PASSWORD", "Your current password is incorrect.");
        }
        PasswordPolicy.require(request.newPassword());
        if (request.newPassword().equals(request.currentPassword())) {
            throw ApiException.badRequest("PASSWORD_UNCHANGED", "Choose a password different from the current one.");
        }
        managed.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        managed.setMustChangePassword(false);
        accounts.save(managed);
    }

    private boolean usable(UserAccount a) {
        if (!a.isEnabled()) {
            return false;
        }
        return a.getRole() == Role.ADMIN
                || (a.getEmployee() != null && a.getEmployee().isActive() && !a.getEmployee().isDeleted());
    }

    private String displayName(UserAccount a) {
        return a.getEmployee() != null ? a.getEmployee().getName() : "Administrator";
    }
}
