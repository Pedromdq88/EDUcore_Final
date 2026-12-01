package com.educore.sge.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;
import com.educore.sge.shared.Rol;

public interface AuthUserRepository extends JpaRepository<AuthUser, String> {
    List<AuthUser> findByTenantIdAndRoleAndEnabledTrueOrderById(String tenantId, Rol role);
    Optional<AuthUser> findByTenantIdAndEmailIgnoreCase(String tenantId, String email);
    Optional<AuthUser> findByTenantIdAndTutorId(String tenantId, String tutorId);
    Optional<AuthUser> findByTenantIdAndStaffId(String tenantId, String staffId);
}
