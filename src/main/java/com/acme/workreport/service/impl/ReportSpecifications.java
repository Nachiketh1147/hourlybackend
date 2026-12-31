package com.acme.workreport.service.impl;

import com.acme.workreport.domain.EmployeeReport;
import com.acme.workreport.domain.ReportStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class ReportSpecifications {

    private ReportSpecifications() {
    }

    static Specification<EmployeeReport> search(Long employeeId, LocalDate from, LocalDate to, Long periodId, ReportStatus status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (employeeId != null) {
                predicates.add(cb.equal(root.get("employee").get("id"), employeeId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("reportDate"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("reportDate"), to));
            }
            if (periodId != null) {
                predicates.add(cb.equal(root.get("period").get("id"), periodId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
