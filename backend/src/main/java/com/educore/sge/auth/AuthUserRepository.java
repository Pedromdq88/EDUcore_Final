package com.educore.sge.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import java.util.List;
import com.educore.sge.shared.Rol;

public interface AuthUserRepository extends JpaRepository<AuthUser, String> {
    String ELIGIBLE_STUDENTS = """
        SELECT sa.student_id FROM student_accounts sa
        JOIN students s ON s.id = sa.student_id AND s.tenant_id = sa.tenant_id
        JOIN tenants school ON school.id = sa.tenant_id
        WHERE sa.tenant_id = :tenant AND s.status = 'ACTIVE'
          AND school.education_level IN ('PRIMARIA', 'SECUNDARIA')
          AND (s.dni_status IS NULL OR s.dni_status = 'FISICO')
          AND s.document_number REGEXP '^[0-9]{6,8}$'
          AND EXISTS (SELECT 1 FROM student_tutors st WHERE st.student_id = s.id)
        """;

    @Query(value = ELIGIBLE_STUDENTS + " AND sa.auth_user_id = :userId", nativeQuery = true)
    Optional<String> eligibleStudentId(String tenant, String userId);

    @Query(value = """
        SELECT u.* FROM auth_users u
        JOIN student_accounts sa ON sa.auth_user_id = u.id AND sa.tenant_id = u.tenant_id
        JOIN students s ON s.id = sa.student_id AND s.tenant_id = sa.tenant_id
        WHERE u.tenant_id = :tenant AND u.enabled = TRUE AND u.role = 'STUDENT'
          AND s.document_number = :dni
        """, nativeQuery = true)
    List<AuthUser> findStudentLogins(String tenant, String dni);

    List<AuthUser> findByTenantIdAndRoleAndEnabledTrueOrderById(String tenantId, Rol role);
    Optional<AuthUser> findByTenantIdAndEmailIgnoreCase(String tenantId, String email);
    Optional<AuthUser> findByTenantIdAndTutorId(String tenantId, String tutorId);
    Optional<AuthUser> findByTenantIdAndStaffId(String tenantId, String staffId);
}
