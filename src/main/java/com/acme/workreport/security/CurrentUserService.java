package com.acme.workreport.security;

import com.acme.workreport.domain.Employee;
import com.acme.workreport.domain.Role;
import com.acme.workreport.domain.UserAccount;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

/**
 * Resolves the caller from the verified JWT subject on every request, so deactivating or deleting an
 * employee takes effect immediately even if their token has not expired yet.
 */
@Service
@RequiredArgsConstructor
public class CurrentUserService {

    private final UserAccountRepository accounts;

    public UserAccount account(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Please sign in.");
        }
        UserAccount account = accounts.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Please sign in."));
        if (!account.isEnabled()) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "This account is disabled.");
        }
        return account;
    }

    /** The active employee behind the caller; never returns someone else's identity. */
    public Employee requireEmployee(Authentication auth) {
        UserAccount account = account(auth);
        Employee employee = account.getEmployee();
        if (account.getRole() != Role.EMPLOYEE || employee == null) {
            throw ApiException.forbidden("EMPLOYEE_ONLY", "Only employees can use this feature.");
        }
        if (employee.isDeleted() || !employee.isActive()) {
            throw ApiException.forbidden("ACCOUNT_DISABLED", "This account is disabled.");
        }
        if (account.isMustChangePassword()) {
            throw ApiException.forbidden("PASSWORD_CHANGE_REQUIRED", "Change your temporary password to continue.");
        }
        return employee;
    }
}
