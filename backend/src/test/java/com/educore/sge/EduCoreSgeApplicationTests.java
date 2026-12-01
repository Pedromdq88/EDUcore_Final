package com.educore.sge;

import com.educore.sge.auth.AuthService;
import com.educore.sge.auth.AuthUser;
import com.educore.sge.auth.AuthUserRepository;
import com.educore.sge.institution.infrastructure.entity.TenantJpaEntity;
import com.educore.sge.institution.infrastructure.repository.TenantJpaRepository;
import com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import com.educore.sge.shared.Rol;
import com.educore.sge.shared.exception.ApiErrorAdvice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "EDUCORE_MYSQL_INTEGRATION", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "educore.bootstrap.director-email=director-test@example.invalid",
        "educore.bootstrap.director-password=integration-test-only",
        "educore.directorship.directory=target/test-directorship"
})
class EduCoreSgeApplicationTests {
    private static final String STAFF = "/api/v1/institution/staff";
    private static final String PASSWORD = "integration-password";
    private static final String PRINCIPAL_EMAIL = "principal@example.invalid";
    private static final String SUCCESSOR_EMAIL = "successor@example.invalid";
    private static final String ADMIN_EMAIL = "admin@example.invalid";

    @Autowired private WebApplicationContext web;
    @Autowired private TenantJpaRepository tenants;
    @Autowired private AuthUserRepository users;
    @Autowired private AuthService auth;
    @Autowired private PasswordEncoder passwords;
    @Autowired private StudentJpaRepository students;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    void contextLoads() {
    }

    @Test
    void repeatedLoginEmailInTheSameSchoolReturnsConflict() {
        String tenantId = tenants.findInstitutionIds().getFirst();
        var account = new AuthUser();
        account.id = UUID.randomUUID().toString();
        account.tenantId = tenantId;
        account.email = account.id + "@example.invalid";
        account.passwordHash = "test-hash";
        account.role = Rol.TUTOR;
        users.save(account);
        try {
            var duplicate = new AuthUser();
            duplicate.id = UUID.randomUUID().toString();
            duplicate.tenantId = tenantId;
            duplicate.email = account.email.toUpperCase(Locale.ROOT);
            duplicate.passwordHash = "other-hash";
            duplicate.role = Rol.ADMINISTRATIVE;
            var failure = assertThrows(DataIntegrityViolationException.class, () -> users.saveAndFlush(duplicate));
            assertEquals(409, new ApiErrorAdvice().accountConflict(failure).getStatusCode().value());
        } finally {
            users.deleteById(account.id);
        }
    }

    @Test
    void passwordUpdateDoesNotRestoreAnOldRoleOrReactivateAnAccount() {
        String tenantId = tenants.findInstitutionIds().getFirst();
        var account = new AuthUser();
        account.id = UUID.randomUUID().toString();
        account.tenantId = tenantId;
        account.email = account.id + "@example.invalid";
        account.passwordHash = "old-hash";
        account.role = Rol.DIRECTOR;
        users.save(account);
        try {
            var independent = new TransactionTemplate(transactions);
            independent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            new TransactionTemplate(transactions).executeWithoutResult(ignored -> {
                var changingPassword = users.findById(account.id).orElseThrow();
                independent.executeWithoutResult(concurrent -> {
                    var changingAccess = users.findById(account.id).orElseThrow();
                    changingAccess.role = Rol.TEACHER;
                    changingAccess.enabled = false;
                });
                changingPassword.passwordHash = "new-hash";
            });
            var updated = users.findById(account.id).orElseThrow();
            assertEquals("new-hash", updated.passwordHash);
            assertEquals(Rol.TEACHER, updated.role);
            assertFalse(updated.enabled);
        } finally {
            users.deleteById(account.id);
        }
    }

    @Test
    @Transactional
    void countsConfirmedActiveSiblingsFromBothSidesWithoutChangingDeclaredTotals() {
        String tenantId = tenants.findInstitutionIds().getFirst();
        String first = "audit-siblings-a";
        String second = "audit-siblings-b";
        String enrollment = """
                INSERT INTO students(id, tenant_id, first_name, last_name, document_number, birth_date,
                    academic_year, sibling_count, siblings_in_this_school)
                VALUES (?, ?, 'Prueba', 'Hermanos', ?, '2022-01-01', 2026, ?, 9)
                """;
        jdbc.update(enrollment, first, tenantId, "89122441", 3);
        jdbc.update(enrollment, second, tenantId, "89122442", 4);
        students.confirmSiblingLink(tenantId, first, second);

        var older = students.findById(first).orElseThrow();
        var younger = students.findById(second).orElseThrow();
        assertEquals(1, older.getSiblingsInThisSchool());
        assertEquals(1, younger.getSiblingsInThisSchool());
        assertEquals(3, older.getSiblingCount());
        assertEquals(4, younger.getSiblingCount());
    }

    @Test
    void protectsStaffAndTransfersThePrincipalRoleOnlyAfterExactConfirmation() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(web).apply(springSecurity()).build();
        TenantJpaEntity school = new TenantJpaEntity();
        school.setId(UUID.randomUUID().toString());
        school.setSlug(school.getId());
        school.setName("Escuela de prueba");
        String tenant = tenants.save(school).getId();
        try {
            AuthUser initial = new AuthUser();
            initial.id = UUID.randomUUID().toString();
            initial.tenantId = tenant;
            initial.email = PRINCIPAL_EMAIL;
            initial.role = Rol.DIRECTOR;
            initial.passwordHash = passwords.encode(PASSWORD);
            users.save(initial);
            String principal = auth.login(tenant, PRINCIPAL_EMAIL, PASSWORD).token();
            String principalId = createStaff(mvc, tenant, principal, PRINCIPAL_EMAIL, "DIRECTOR", "30111222");
            mvc.perform(as(get(STAFF + "/" + principalId), tenant, principal))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.principalDirector").value(true));
            mvc.perform(as(post(STAFF + "/" + principalId + "/baja"), tenant, principal))
                    .andExpect(status().isForbidden());

            String adminId = createStaff(mvc, tenant, principal, ADMIN_EMAIL, "ADMINISTRATIVE", "30111223");
            String admin = activateTestLogin(tenant, ADMIN_EMAIL, "30111223");
            mvc.perform(as(post(STAFF + "/" + adminId + "/baja"), tenant, admin))
                    .andExpect(status().isForbidden());
            mvc.perform(as(get(STAFF + "/" + adminId), tenant, admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.canDeactivate").value(false));
            mvc.perform(as(post(STAFF + "/" + principalId + "/baja"), tenant, admin))
                    .andExpect(status().isForbidden());
            mvc.perform(as(json(put(STAFF + "/" + principalId), staff(PRINCIPAL_EMAIL, "TEACHER", "30111222")), tenant, admin))
                    .andExpect(status().isForbidden());
            mvc.perform(as(json(post(STAFF), staff(SUCCESSOR_EMAIL, "DIRECTOR", "30111224")), tenant, admin))
                    .andExpect(status().isForbidden());
            String teacherId = createStaff(mvc, tenant, admin, "teacher@example.invalid", "TEACHER", "30111225");
            mvc.perform(as(json(put(STAFF + "/" + teacherId),
                            staff("teacher@example.invalid", "DIRECTOR", "30111225")), tenant, admin))
                    .andExpect(status().isForbidden());

            String successorId = createStaff(mvc, tenant, principal, SUCCESSOR_EMAIL, "DIRECTOR", "30111224");
            String successor = activateTestLogin(tenant, SUCCESSOR_EMAIL, "30111224");
            mvc.perform(as(post(STAFF + "/" + principalId + "/baja"), tenant, successor))
                    .andExpect(status().isConflict());
            mvc.perform(as(json(put(STAFF + "/" + principalId), staff(PRINCIPAL_EMAIL, "TEACHER", "30111222")), tenant, successor))
                    .andExpect(status().isConflict());
            mvc.perform(as(transfer(successorId, "confirmar"), tenant, principal)).andExpect(status().isBadRequest());
            mvc.perform(as(transfer(successorId, "CONFIRMAR"), tenant, admin)).andExpect(status().isForbidden());
            try (var executor = Executors.newFixedThreadPool(2)) {
                var first = executor.submit(() -> mvc.perform(as(transfer(successorId, "CONFIRMAR"), tenant, principal))
                        .andReturn().getResponse().getStatus());
                var second = executor.submit(() -> mvc.perform(as(transfer(successorId, "CONFIRMAR"), tenant, principal))
                        .andReturn().getResponse().getStatus());
                assertEquals(Set.of(204, 403), Set.of(first.get(), second.get()));
            }
            mvc.perform(as(get(STAFF + "/" + successorId), tenant, principal))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.principalDirector").value(true))
                    .andExpect(jsonPath("$.canDeactivate").value(false));
            mvc.perform(as(transfer(successorId, "CONFIRMAR"), tenant, principal)).andExpect(status().isForbidden());
            mvc.perform(as(post(STAFF + "/" + principalId + "/baja"), tenant, successor))
                    .andExpect(status().isOk());
            assertEquals(1, users.findByTenantIdAndRoleAndEnabledTrueOrderById(tenant, Rol.DIRECTOR).size());
        } finally {
            tenants.deleteById(tenant);
        }
    }

    private String createStaff(MockMvc mvc, String tenant, String token, String email, String role, String dni)
            throws Exception {
        mvc.perform(as(json(post(STAFF), staff(email, role, dni)), tenant, token)).andExpect(status().isOk());
        return users.findByTenantIdAndEmailIgnoreCase(tenant, email).orElseThrow().staffId;
    }

    private String activateTestLogin(String tenant, String email, String dni) {
        String initial = auth.login(tenant, email, dni).token();
        auth.changePassword(tenant, email, dni, PASSWORD, initial);
        return auth.login(tenant, email, PASSWORD).token();
    }

    private static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String tenant, String token) {
        return request.header("X-Institution-Id", tenant).header("Authorization", "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String staff(String email, String role, String dni) {
        return """
                {"firstName":"Personal","lastName":"Prueba","email":"%s","role":"%s",
                 "documentNumber":"%s","hireDate":"2026-03-01","assignments":[]}
                """.formatted(email, role, dni);
    }

    private static MockHttpServletRequestBuilder transfer(String id, String confirmation) {
        return json(post(STAFF + "/" + id + "/principal-director"), """
                {"expectedEmail":"%s","confirmation":"%s"}
                """.formatted(SUCCESSOR_EMAIL, confirmation));
    }
}
