package com.educore.sge.auth;

import com.educore.sge.institution.infrastructure.entity.TenantJpaEntity;
import com.educore.sge.institution.infrastructure.entity.StaffJpaEntity;
import com.educore.sge.institution.infrastructure.repository.StaffJpaRepository;
import com.educore.sge.institution.infrastructure.repository.TenantJpaRepository;
import com.educore.sge.shared.Rol;
import com.educore.sge.shared.domain.EducationLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Provisionamiento explícito, sin contraseñas de demostración grabadas en el código. */
@Component
public class DirectorBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DirectorBootstrap.class);
    private final AuthUserRepository users;
    private final TenantJpaRepository tenants;
    private final StaffJpaRepository staff;
    private final PasswordEncoder encoder;
    private final TransactionTemplate transaction;

    @Value("${educore.bootstrap.director-email:}") private String email;
    @Value("${educore.bootstrap.director-password:}") private String password;
    @Value("${educore.bootstrap.tenant-id:}") private String tenantId;
    @Value("${educore.bootstrap.school-name:}") private String schoolName;
    @Value("${EDUCORE_BOOTSTRAP_SCHOOL_SLUG:}") private String schoolSlug;
    @Value("${EDUCORE_BOOTSTRAP_EDUCATION_LEVEL:JARDIN}") private EducationLevel educationLevel;

    public DirectorBootstrap(AuthUserRepository users, TenantJpaRepository tenants,
                             StaffJpaRepository staff, PasswordEncoder encoder, PlatformTransactionManager transactionManager) {
        this.users = users;
        this.tenants = tenants;
        this.staff = staff;
        this.encoder = encoder;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }
    @Override
    public void run(ApplicationArguments ignored) {
        if (!email.isBlank() || !password.isBlank() || !schoolSlug.isBlank()) {
            transaction.executeWithoutResult(status -> {
                String schoolId = selectInitialSchool(tenants.findInstitutionIds());
                if (schoolId != null) ensurePrincipal(schoolId, true);
            });
        }
        for (String schoolId : tenants.findInstitutionIds()) {
            transaction.executeWithoutResult(status -> ensurePrincipal(schoolId, false));
        }
    }

    private String selectInitialSchool(List<String> schoolIds) {
        if (email.isBlank() || password.length() < 12 || password.length() > 72) {
            throw new IllegalStateException("DIRECTOR: configurá correo y contraseña entre 12 y 72 caracteres; no se permiten credenciales vacías.");
        }
        if (!tenantId.isBlank()) {
            if (!schoolSlug.isBlank())
                throw new IllegalStateException("Configurá el ID de una escuela existente o el slug de la escuela nueva.");
            if (!schoolIds.contains(tenantId)) {
                throw new IllegalStateException("Institución configurada para el director no existe: " + tenantId);
            }
            return tenantId;
        }
        if (!schoolSlug.isBlank()) {
            String slug = schoolSlug.strip();
            if (!slug.matches("[a-z0-9]+(?:-[a-z0-9]+)*") || slug.length() > 255)
                throw new IllegalStateException("El slug debe usar minúsculas, números y guiones, hasta 255 caracteres.");
            return tenants.findBySlug(slug).map(school -> {
                if (school.getEducationLevel() != educationLevel)
                    throw new IllegalStateException("El slug ya pertenece a una escuela de otro nivel.");
                return school.getId();
            }).orElseGet(() -> createSchool(slug));
        }
        if (schoolIds.size() == 1) return schoolIds.getFirst();
        if (schoolIds.isEmpty() && !schoolName.isBlank()) {
            return createSchool(UUID.randomUUID().toString());
        }
        if (schoolIds.size() > 1 && schoolIds.stream().allMatch(id ->
                !users.findByTenantIdAndRoleAndEnabledTrueOrderById(id, Rol.DIRECTOR).isEmpty())) return null;
        throw new IllegalStateException("Para provisionar un director se requiere exactamente una institución o EDUCORE_DIRECTOR_TENANT_ID.");
    }

    private String createSchool(String slug) {
        String name = schoolName.strip();
        if (name.isEmpty() || name.length() > 150)
            throw new IllegalStateException("Configurá un nombre de escuela de hasta 150 caracteres.");
        TenantJpaEntity school = new TenantJpaEntity();
        school.setId(UUID.randomUUID().toString());
        school.setSlug(slug);
        school.setName(name);
        school.setEducationLevel(educationLevel);
        return tenants.save(school).getId();
    }

    private void provisionInitialDirector(TenantJpaEntity school) {
        if (users.findByTenantIdAndEmailIgnoreCase(school.getId(), email.trim()).isPresent()) {
            throw new IllegalStateException("El correo configurado para el director inicial ya está registrado en la escuela.");
        }
        AuthUser user = new AuthUser();
        user.id = UUID.randomUUID().toString();
        user.email = email.trim().toLowerCase(java.util.Locale.ROOT);
        user.passwordHash = encoder.encode(password);
        user.tenantId = school.getId();
        user.role = Rol.DIRECTOR;
        linkStaff(user);
        users.save(user);
        log.info("Cuenta DIRECTOR creada para {} (correo: {}).", school.getName(), user.email);
    }

    private void ensurePrincipal(String schoolId, boolean canProvision) {
        TenantJpaEntity school = tenants.lockById(schoolId).orElseThrow();
        List<AuthUser> directors = users.findByTenantIdAndRoleAndEnabledTrueOrderById(schoolId, Rol.DIRECTOR);
        if (directors.isEmpty()) {
            if (canProvision) {
                provisionInitialDirector(school);
                return;
            }
            throw new IllegalStateException("La institución " + schoolId +
                    " requiere un director activo. Configurá EDUCORE_DIRECTOR_EMAIL y EDUCORE_DIRECTOR_PASSWORD para el alta inicial.");
        }
        for (AuthUser director : directors) {
            if (director.staffId == null) linkStaff(director);
        }
    }

    private void linkStaff(AuthUser director) {
        var existing = staff.findAllByTenantId(director.tenantId).stream()
                .filter(person -> director.email.equalsIgnoreCase(person.getEmail())).findFirst();
        if (existing.isPresent()) {
            StaffJpaEntity person = existing.get();
            if (person.getRole() != Rol.DIRECTOR || !"ACTIVE".equalsIgnoreCase(person.getStatus())
                    || users.findByTenantIdAndStaffId(director.tenantId, person.getId()).isPresent()) {
                throw new IllegalStateException("El correo del director ya está asociado a otro legajo en la institución " + director.tenantId);
            }
            director.staffId = person.getId();
            return;
        }
        StaffJpaEntity person = new StaffJpaEntity();
        person.setId(UUID.randomUUID().toString());
        person.setTenantId(director.tenantId);
        person.setFirstName("Director");
        person.setLastName("Institucional");
        person.setEmail(director.email);
        person.setPassword("AUTH_USERS_MANAGED");
        person.setRole(Rol.DIRECTOR);
        person.setHireDate(LocalDate.now());
        director.staffId = staff.save(person).getId();
    }
}
