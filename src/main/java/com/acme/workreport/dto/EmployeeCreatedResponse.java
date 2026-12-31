package com.acme.workreport.dto;

/** The temporary password is shown exactly once; only its hash is stored. */
public record EmployeeCreatedResponse(EmployeeResponse employee, String temporaryPassword) {
}
