package com.acme.workreport.repository;

import com.acme.workreport.domain.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByIdAndDeletedFalse(Long id);

    List<Employee> findAllByDeletedFalseOrderByNameAsc();

    boolean existsByEmailIgnoreCaseAndDeletedFalse(String email);

    boolean existsByEmailIgnoreCaseAndDeletedFalseAndIdNot(String email, Long id);

    long countByActiveTrueAndDeletedFalse();

    /** Employees expected to report for a period closing at {@code deadline}. */
    List<Employee> findByActiveTrueAndDeletedFalseAndCreatedAtBeforeOrderByNameAsc(Instant deadline);

    long countByActiveTrueAndDeletedFalseAndCreatedAtBefore(Instant deadline);
}
