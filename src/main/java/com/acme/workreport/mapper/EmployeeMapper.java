package com.acme.workreport.mapper;

import com.acme.workreport.domain.Employee;
import com.acme.workreport.dto.EmployeeResponse;
import org.springframework.stereotype.Component;

@Component
public class EmployeeMapper {
    public EmployeeResponse toResponse(Employee e) {
        return new EmployeeResponse(e.getId(), e.getName(), e.getEmail(), e.isActive(), e.getCreatedAt());
    }
}
