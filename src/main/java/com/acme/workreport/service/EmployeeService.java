package com.acme.workreport.service;

import com.acme.workreport.dto.*;

import java.util.List;

public interface EmployeeService {
    List<EmployeeResponse> list();

    EmployeeCreatedResponse create(EmployeeRequest request);

    EmployeeResponse update(Long id, EmployeeRequest request);

    EmployeeResponse setActive(Long id, boolean active);

    void delete(Long id);

    PasswordResetResponse resetPassword(Long id);
}
