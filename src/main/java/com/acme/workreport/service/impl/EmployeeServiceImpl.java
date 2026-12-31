package com.acme.workreport.service.impl;

import com.acme.workreport.config.AppProperties;
import com.acme.workreport.domain.Employee;
import com.acme.workreport.domain.Role;
import com.acme.workreport.domain.UserAccount;
import com.acme.workreport.dto.*;
import com.acme.workreport.exception.ApiException;
import com.acme.workreport.mapper.EmployeeMapper;
import com.acme.workreport.repository.EmployeeRepository;
import com.acme.workreport.repository.UserAccountRepository;
import com.acme.workreport.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeRepository employees;
    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final EmployeeMapper mapper;
    private final Clock clock;
    private final AppProperties props;

    @Override
    @Transactional(readOnly = true)
    public List<EmployeeResponse> list() {
        return employees.findAllByDeletedFalseOrderByNameAsc().stream().map(mapper::toResponse).toList();
    }

    @Override
    @Transactional
    public EmployeeCreatedResponse create(EmployeeRequest request) {
        String name = request.name().trim();
        String email = normalize(request.email());
        if (employees.existsByEmailIgnoreCaseAndDeletedFalse(email) || accounts.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("EMAIL_IN_USE", "An employee with this email already exists.");
        }
        Employee employee = new Employee();
        employee.setName(name);
        employee.setEmail(email);
        employee.setActive(true);
        // Expectation to report starts from the moment the employee is created (business clock).
        employee.setCreatedAt(clock.instant());
        employee = employees.save(employee);

        String temporaryPassword = props.getSecurity().getDefaultEmployeePassword();
        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setRole(Role.EMPLOYEE);
        account.setEmployee(employee);
        account.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        account.setEnabled(true);
        account.setMustChangePassword(props.getSecurity().isForcePasswordChange());
        accounts.save(account);

        return new EmployeeCreatedResponse(mapper.toResponse(employee), temporaryPassword);
    }

    @Override
    @Transactional
    public EmployeeResponse update(Long id, EmployeeRequest request) {
        Employee employee = find(id);
        String email = normalize(request.email());
        if (employees.existsByEmailIgnoreCaseAndDeletedFalseAndIdNot(email, id)) {
            throw ApiException.conflict("EMAIL_IN_USE", "An employee with this email already exists.");
        }
        UserAccount account = accounts.findByEmployeeId(id).orElseThrow();
        if (!account.getEmail().equalsIgnoreCase(email) && accounts.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("EMAIL_IN_USE", "An account with this email already exists.");
        }
        employee.setName(request.name().trim());
        employee.setEmail(email);
        account.setEmail(email);
        accounts.save(account);
        return mapper.toResponse(employees.save(employee));
    }

    @Override
    @Transactional
    public EmployeeResponse setActive(Long id, boolean active) {
        Employee employee = find(id);
        employee.setActive(active);
        accounts.findByEmployeeId(id).ifPresent(a -> {
            a.setEnabled(active);
            accounts.save(a);
        });
        return mapper.toResponse(employees.save(employee));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Employee employee = find(id);
        // Soft delete: the employee row and every report stay for permanent history; only the login is removed.
        employee.setActive(false);
        employee.setDeleted(true);
        employees.save(employee);
        accounts.findByEmployeeId(id).ifPresent(accounts::delete);
    }

    @Override
    @Transactional
    public PasswordResetResponse resetPassword(Long id) {
        find(id);
        UserAccount account = accounts.findByEmployeeId(id).orElseThrow();
        String temporaryPassword = props.getSecurity().getDefaultEmployeePassword();
        account.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        account.setMustChangePassword(props.getSecurity().isForcePasswordChange());
        accounts.save(account);
        return new PasswordResetResponse(temporaryPassword);
    }

    private Employee find(Long id) {
        return employees.findByIdAndDeletedFalse(id).orElseThrow(() -> ApiException.notFound("Employee not found."));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
