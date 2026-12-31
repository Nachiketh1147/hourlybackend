package com.acme.workreport.config;

import com.acme.workreport.domain.Role;
import com.acme.workreport.domain.UserAccount;
import com.acme.workreport.repository.UserAccountRepository;
import com.acme.workreport.security.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/** Creates the first administrator from environment variables when no admin exists yet. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserAccountRepository accounts;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    @Override
    public void run(ApplicationArguments args) {
        if (accounts.existsByRole(Role.ADMIN)) {
            return;
        }
        String email = props.getBootstrap().getAdminEmail();
        String password = props.getBootstrap().getAdminPassword();
        if (email == null || email.isBlank() || !PasswordPolicy.isAcceptable(password)) {
            log.error("No administrator exists. Set ADMIN_EMAIL and ADMIN_PASSWORD (10+ chars, letter and digit) and restart.");
            return;
        }
        UserAccount admin = new UserAccount();
        admin.setEmail(email.trim().toLowerCase(Locale.ROOT));
        admin.setPasswordHash(encoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setMustChangePassword(false);
        accounts.save(admin);
        log.info("Created initial administrator {}", admin.getEmail());
    }
}
