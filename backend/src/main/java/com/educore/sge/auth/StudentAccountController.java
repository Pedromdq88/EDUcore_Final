package com.educore.sge.auth;

import com.educore.sge.auth.mail.EmailProofService;
import com.educore.sge.auth.security.LoginAttemptLimiter;
import com.educore.sge.institution.infrastructure.repository.TenantJpaRepository;
import com.educore.sge.kindergarten.infrastructure.entity.StudentJpaEntity;
import com.educore.sge.kindergarten.infrastructure.entity.StudentStatus;
import com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository;
import com.educore.sge.shared.Rol;
import com.educore.sge.shared.domain.EducationLevel;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth/student-account")
public class StudentAccountController {
    private final AuthService auth;
    private final AuthUserRepository users;
    private final StudentJpaRepository students;
    private final TenantJpaRepository tenants;
    private final RoleScopeService scopes;
    private final PasswordEncoder passwords;
    private final EmailProofService proof;
    private final LoginAttemptLimiter attempts;
    private final JdbcTemplate jdbc;

    public StudentAccountController(AuthService auth, AuthUserRepository users, StudentJpaRepository students,
                                    TenantJpaRepository tenants, RoleScopeService scopes, PasswordEncoder passwords,
                                    EmailProofService proof, LoginAttemptLimiter attempts, JdbcTemplate jdbc) {
        this.auth = auth;
        this.users = users;
        this.students = students;
        this.tenants = tenants;
        this.scopes = scopes;
        this.passwords = passwords;
        this.proof = proof;
        this.attempts = attempts;
        this.jdbc = jdbc;
    }

    public record StudentLogin(String institutionId, String dni, String password) {}
    public record SetPassword(String code, String password) {}
    public record PersonalEmail(String email, String code) {}

    @PostMapping("/login")
    @Transactional
    public AuthService.LoginResult login(@RequestBody StudentLogin request, HttpServletRequest http) {
        if (request.institutionId() == null || request.institutionId().isBlank()
                || request.dni() == null || !request.dni().matches("[0-9]{6,8}")
                || request.password() == null || request.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresá la institución, el DNI y la contraseña.");
        String tenant = request.institutionId();
        String key = "student:" + request.dni();
        String ip = http.getRemoteAddr();
        attempts.check(tenant, key, ip);
        var candidates = users.findStudentLogins(tenant, request.dni());
        var user = candidates.size() == 1 ? candidates.getFirst() : null;
        if (user == null || users.eligibleStudentId(tenant, user.id).isEmpty()
                || !unambiguousDni(tenant, request.dni()) || !passwords.matches(request.password(), user.passwordHash)) {
            attempts.failed(tenant, key, ip);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas o cuenta pendiente.");
        }
        attempts.succeeded(tenant, key, ip);
        return auth.issueSession(user);
    }

    @GetMapping("/linked/{studentId}")
    @PreAuthorize("hasRole('TUTOR')")
    public Map<String, Object> linked(@RequestHeader("X-Institution-Id") String tenant,
                                      @PathVariable String studentId, Authentication actor) {
        String tutor = scopes.verifiedTutorId(actor, tenant);
        var student = students.findById(studentId).filter(s -> tenant.equals(s.getTenantId())
                        && students.existsByIdAndTutorsId(studentId, tutor))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alumno no disponible."));
        requireSchool(tenant);
        return Map.of("name", student.getFirstName() + " " + student.getLastName(),
                "canManage", students.findPrimaryTutorId(studentId).filter(tutor::equals).isPresent(),
                "eligible", eligibleForActivation(student) && unambiguousDni(tenant, student.getDocumentNumber()),
                "activated", accountId(tenant, studentId) != null);
    }

    @PostMapping("/linked/{studentId}/code")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('TUTOR')")
    @Transactional
    public void requestCode(@RequestHeader("X-Institution-Id") String tenant,
                            @PathVariable String studentId, Authentication actor) {
        requirePrimaryTutor(tenant, studentId, actor);
        proof.request(tenant, "student-password:" + studentId + ":" + account(actor).accountId(), actor.getName());
    }

    @PutMapping("/linked/{studentId}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('TUTOR')")
    @Transactional
    public void setPassword(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String studentId,
                            @RequestBody SetPassword request, Authentication actor) {
        var student = requirePrimaryTutor(tenant, studentId, actor);
        String password = request.password();
        if (password == null || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72
                || password.isBlank() || password.strip().equals(student.getDocumentNumber()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elegí una contraseña de al menos 12 caracteres y hasta 72 bytes.");
        verify(tenant, "student-password:" + studentId + ":" + account(actor).accountId(), actor.getName(), request.code());
        String id = accountId(tenant, studentId);
        if (id != null) {
            var existing = users.findById(id)
                    .filter(user -> tenant.equals(user.tenantId) && user.role == Rol.STUDENT)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Cuenta de alumno inconsistente."));
            existing.passwordHash = passwords.encode(password);
            auth.revokeSessions(id);
            return;
        }
        var user = new AuthUser();
        user.id = UUID.randomUUID().toString();
        user.tenantId = tenant;
        user.email = user.id + "@students.invalid";
        user.passwordHash = passwords.encode(password);
        user.role = Rol.STUDENT;
        users.saveAndFlush(user);
        jdbc.update("""
                INSERT INTO student_accounts(tenant_id, student_id, auth_user_id) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE auth_user_id = ?
                """, tenant, studentId, user.id, user.id);
    }

    @GetMapping("/profile")
    @PreAuthorize("hasRole('STUDENT')")
    public Map<String, String> profile(@RequestHeader("X-Institution-Id") String tenant, Authentication actor) {
        String userId = account(actor).accountId();
        String email = jdbc.queryForObject(
                "SELECT personal_email FROM student_accounts WHERE tenant_id = ? AND auth_user_id = ?",
                String.class, tenant, userId);
        return Map.of("email", email == null ? "" : email);
    }

    @PostMapping("/profile/email/code")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('STUDENT')")
    public void requestPersonalEmail(@RequestHeader("X-Institution-Id") String tenant,
                                     @RequestBody PersonalEmail request, Authentication actor) {
        proof.request(tenant, "student-email:" + account(actor).accountId(), request.email());
    }

    @PutMapping("/profile/email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('STUDENT')")
    public void confirmPersonalEmail(@RequestHeader("X-Institution-Id") String tenant,
                                     @RequestBody PersonalEmail request, Authentication actor) {
        String userId = account(actor).accountId();
        String email = proof.normalized(request.email());
        verify(tenant, "student-email:" + userId, email, request.code());
        jdbc.update("UPDATE student_accounts SET personal_email = ? WHERE tenant_id = ? AND auth_user_id = ?",
                email, tenant, userId);
    }

    static SessionAuthFilter.SessionIdentity account(Authentication actor) {
        if (actor.getDetails() instanceof SessionAuthFilter.SessionIdentity identity) return identity;
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    private StudentJpaEntity requirePrimaryTutor(String tenant, String studentId, Authentication actor) {
        requireSchool(tenant);
        String tutor = scopes.verifiedTutorId(actor, tenant);
        var student = students.lockStudent(tenant, studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alumno no disponible."));
        if (students.findPrimaryTutorId(studentId).filter(tutor::equals).isEmpty())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo el tutor principal puede gestionar la cuenta.");
        if (!eligibleForActivation(student) || !unambiguousDni(tenant, student.getDocumentNumber()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El alumno debe estar activo y tener un DNI válido y único.");
        return student;
    }

    private void requireSchool(String tenant) {
        var level = tenants.findById(tenant).map(school -> school.getEducationLevel()).orElse(null);
        if (level != EducationLevel.PRIMARIA && level != EducationLevel.SECUNDARIA)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Función disponible en Primaria y Secundaria.");
    }

    private static boolean eligibleForActivation(StudentJpaEntity student) {
        return student.getStatus() == StudentStatus.ACTIVE
                && (student.getDniStatus() == null || "FISICO".equals(student.getDniStatus().name()))
                && student.getDocumentNumber() != null && student.getDocumentNumber().matches("[0-9]{6,8}");
    }

    private boolean unambiguousDni(String tenant, String dni) {
        return Integer.valueOf(1).equals(jdbc.queryForObject(
                "SELECT COUNT(*) FROM students WHERE tenant_id = ? AND document_number = ? AND status = 'ACTIVE'",
                Integer.class, tenant, dni));
    }

    private String accountId(String tenant, String studentId) {
        return jdbc.queryForList("SELECT auth_user_id FROM student_accounts WHERE tenant_id = ? AND student_id = ?",
                String.class, tenant, studentId).stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    private void verify(String tenant, String key, String email, String code) {
        if (!proof.verify(tenant, key, email, code))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código es incorrecto o venció.");
        proof.consume(tenant, key, email);
    }
}
