package com.acme.workreport.repository;

import com.acme.workreport.domain.Role;
import com.acme.workreport.domain.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByEmailIgnoreCase(String email);

    Optional<UserAccount> findByEmployeeId(Long employeeId);

    boolean existsByRole(Role role);

    boolean existsByEmailIgnoreCase(String email);
}
