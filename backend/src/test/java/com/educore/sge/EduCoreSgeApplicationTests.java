package com.educore.sge;

import com.educore.sge.auth.AuthService;
import com.educore.sge.auth.AuthUser;
import com.educore.sge.auth.AuthUserRepository;
import com.educore.sge.auth.DirectorBootstrap;
import com.educore.sge.auth.mail.GmailApiSender;
import com.educore.sge.institution.infrastructure.entity.TenantJpaEntity;
import com.educore.sge.institution.infrastructure.repository.TenantJpaRepository;
import com.educore.sge.institution.infrastructure.repository.StaffJpaRepository;
import com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import com.educore.sge.shared.Rol;
import com.educore.sge.shared.domain.EducationLevel;
import com.educore.sge.shared.exception.ApiErrorAdvice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;
import java.util.Locale;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.time.LocalDate;
import java.time.ZoneId;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "EDUCORE_MYSQL_INTEGRATION", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "educore.bootstrap.director-email=director-test@example.invalid",
        "educore.bootstrap.director-password=integration-test-only",
        "educore.bootstrap.school-name=Escuela base de integración",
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
    @Autowired private StaffJpaRepository staff;
    @Autowired private AuthService auth;
    @Autowired private PasswordEncoder passwords;
    @Autowired private StudentJpaRepository students;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactions;
    @MockitoBean private GmailApiSender gmail;

    @Test
    void contextLoads() {
    }

    @ParameterizedTest
    @CsvSource({"PRIMARIA,1° Grado,6", "SECUNDARIA,1° Año,12"})
    @Transactional
    void newSchoolUsesTheSharedSchoolManagementRoutes(EducationLevel level, String firstClassroom, int age)
            throws Exception {
        var bootstrap = new DirectorBootstrap(users, tenants, staff, passwords, transactions);
        String slug = "test-" + UUID.randomUUID();
        ReflectionTestUtils.setField(bootstrap, "email", PRINCIPAL_EMAIL);
        ReflectionTestUtils.setField(bootstrap, "password", PASSWORD);
        ReflectionTestUtils.setField(bootstrap, "tenantId", "");
        ReflectionTestUtils.setField(bootstrap, "schoolName", "Escuela de prueba");
        ReflectionTestUtils.setField(bootstrap, "schoolSlug", slug);
        ReflectionTestUtils.setField(bootstrap, "educationLevel", level);
        bootstrap.run(null);
        bootstrap.run(null);
        var school = tenants.findBySlug(slug).orElseThrow();
        assertEquals(level, school.getEducationLevel());
        assertEquals(1, users.findByTenantIdAndRoleAndEnabledTrueOrderById(school.getId(), Rol.DIRECTOR).size());

        MockMvc mvc = MockMvcBuilders.webAppContextSetup(web).apply(springSecurity()).build();
        String token = auth.login(school.getId(), PRINCIPAL_EMAIL, PASSWORD).token();
        mvc.perform(as(get(STAFF), school.getId(), token)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].principalDirector").value(true));
        mvc.perform(as(post("/api/v1/classrooms-config/defaults"), school.getId(), token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(12))
                .andExpect(jsonPath("$[0].name").value(firstClassroom + " (Mañana)"))
                .andExpect(jsonPath("$[0].minimumAge").value(age));
        String tenant = school.getId();
        entityManager.flush();
        String subjectId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO academic_subjects(id, tenant_id, name) VALUES (?, ?, 'Matemática')", subjectId, tenant);
        String roomName = firstClassroom + " (Mañana)";
        String roomId = jdbc.queryForObject("SELECT id FROM institution_classrooms_config WHERE tenant_id=? AND name=?",
                String.class, tenant, roomName);
        String teacherEmail = "docente@example.invalid";
        String teacherId = createStaff(mvc, tenant, token, teacherEmail, "TEACHER", "30111300");
        String teacherToken = activateTestLogin(tenant, teacherEmail, "30111300");
        entityManager.flush();
        String spaces = "/api/v1/classroom-spaces";
        mvc.perform(as(get(spaces), tenant, teacherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        jdbc.update("""
                INSERT INTO staff_assignments(id, staff_id, tenant_id, subject, classroom, shift)
                VALUES (?, ?, ?, 'Matemática', ?, 'MANANA')
                """, UUID.randomUUID().toString(), teacherId, tenant, roomName);
        mvc.perform(as(get(spaces), tenant, teacherToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subjectId").value(subjectId))
                .andExpect(jsonPath("$[0].canPublish").value(true));
        String currentSpaces = spaces + "/" + LocalDate.now().getYear();
        String posts = currentSpaces + "/" + roomId + "/" + subjectId + "/posts";
        String notice = """
                {"kind":"NOTICE","title":"Aviso","body":"Material para la próxima clase"}
                """;
        mvc.perform(as(json(post(posts), notice), tenant, token)).andExpect(status().isForbidden());
        mvc.perform(as(json(post(currentSpaces + "/otra-aula/" + subjectId + "/posts"), notice), tenant, teacherToken))
                .andExpect(status().isNotFound());
        mvc.perform(as(json(post(posts), """
                {"kind":"TASK","title":"Ejercicios","body":"Resolver los ejercicios","dueDate":"2099-01-01"}
                """), tenant, teacherToken)).andExpect(status().isCreated());
        mvc.perform(as(json(post(posts), notice), tenant, teacherToken)).andExpect(status().isCreated());
        mvc.perform(as(get(posts), tenant, teacherToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(as(post("/api/v1/classrooms-config/defaults"), school.getId(), token))
                .andExpect(status().isConflict());

        int year = LocalDate.now().getYear();
        String birth = LocalDate.of(year - age, 3, 1).toString();
        verifyStudentAccount(mvc, tenant, token, teacherToken, teacherId, roomId, subjectId, year, birth, roomName, posts);
        mvc.perform(as(get("/api/v1/students/classroom-options")
                .param("birthDate", birth).param("academicYear", String.valueOf(year))
                .param("shift", "MANANA"), school.getId(), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.options[0].name").value(firstClassroom + " (Mañana)"));
        for (String path : new String[]{"/api/v1/students", "/api/v1/calendar/events", "/api/v1/announcements"}) {
            mvc.perform(as(get(path), school.getId(), token)).andExpect(status().isOk());
        }
        mvc.perform(as(json(put("/api/v1/classrooms-config/" + roomId), """
                {"name":"Aula renombrada","minimumAge":%d,"shift":"MANANA"}
                """.formatted(age)),tenant,token)).andExpect(status().isOk());
        assertEquals("Aula renombrada",jdbc.queryForObject(
                "SELECT classroom FROM staff_assignments WHERE tenant_id=? AND staff_id=? AND classroom='Aula renombrada'",
                String.class,tenant,teacherId));
        assertEquals(1,jdbc.queryForObject(
                "SELECT COUNT(*) FROM students WHERE tenant_id=? AND classroom='Aula renombrada'",Integer.class,tenant));
        var beforeCombined = mvc.perform(as(get(posts),tenant,teacherToken));
        beforeCombined.andExpect(status().isOk());
        jdbc.update("UPDATE institution_classrooms_config SET shift='AMBOS' WHERE id=?",roomId);
        mvc.perform(as(get(posts),tenant,teacherToken)).andExpect(status().isNotFound());
        jdbc.update("""
                INSERT INTO staff_assignments(id,staff_id,tenant_id,subject,classroom,shift)
                VALUES (?,?,?,'Matemática','Aula renombrada','TARDE')
                """,UUID.randomUUID().toString(),teacherId,tenant);
        entityManager.clear();
        mvc.perform(as(get(posts),tenant,teacherToken)).andExpect(status().isOk());
        tenants.findById(tenant).orElseThrow().setEducationLevel(EducationLevel.JARDIN);
        entityManager.flush();
        mvc.perform(as(get(spaces), tenant, teacherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(as(get(posts), tenant, teacherToken)).andExpect(status().isNotFound());
        mvc.perform(as(get(posts.replace("/posts", "/board")), tenant, teacherToken)).andExpect(status().isNotFound());
        mvc.perform(as(json(post(posts), notice), tenant, teacherToken)).andExpect(status().isNotFound());
        mvc.perform(as(get("/api/v1/announcements"), tenant, teacherToken)).andExpect(status().isOk());
    }

    private void verifyStudentAccount(MockMvc mvc, String tenant, String directorToken, String teacherToken,
                                      String teacherId, String roomId, String subjectId, int year,
                                      String birth, String roomName, String posts) throws Exception {
        String tutorId = UUID.randomUUID().toString();
        String email = "tutor-test@example.invalid";
        jdbc.update("""
                INSERT INTO tutors(id, tenant_id, first_name, last_name, document_number, relationship, email)
                VALUES (?, ?, 'María', 'Prueba', '30111301', 'MADRE', ?)
                """, tutorId, tenant, email);
        var tutor = new AuthUser();
        tutor.id = UUID.randomUUID().toString();
        tutor.tenantId = tenant;
        tutor.email = email;
        tutor.role = Rol.TUTOR;
        tutor.tutorId = tutorId;
        tutor.passwordHash = passwords.encode(PASSWORD);
        users.saveAndFlush(tutor);
        mvc.perform(as(json(post("/api/v1/students"), """
                {"firstName":"Ana","lastName":"Prueba","documentNumber":"89121300","legajoNumber":"0001",
                 "birthDate":"%s","academicYear":%d,"classroom":"%s","studentShift":"MANANA",
                 "tutors":[{"id":"%s"}]}
                """.formatted(birth, year, roomName, tutorId)), tenant, directorToken)).andExpect(status().isOk());
        String studentId = jdbc.queryForObject("SELECT student_id FROM student_accounts WHERE tenant_id=?",
                String.class, tenant);
        String tutorToken = auth.login(tenant, email, PASSWORD).token();
        String endpoint = "/api/v1/auth/student-account";
        String linked = endpoint + "/linked/" + studentId;
        mvc.perform(as(get(linked), tenant, tutorToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.activated").value(false))
                .andExpect(jsonPath("$.eligible").value(true));
        String login = """
                {"institutionId":"%s","dni":"89121300","password":"%s"}
                """.formatted(tenant, PASSWORD);
        mvc.perform(json(post(endpoint + "/login"), login)).andExpect(status().isUnauthorized());

        AtomicReference<String> code = new AtomicReference<>();
        when(gmail.isReady()).thenReturn(true);
        doAnswer(call -> { code.set(call.getArgument(1)); return null; })
                .when(gmail).sendEmailVerificationCode(anyString(), anyString());
        var codeRequest = mvc.perform(as(post(linked + "/code"), tenant, tutorToken)).andReturn().getResponse();
        assertEquals(204, codeRequest.getStatus(), codeRequest.getContentAsString());
        String activation = """
                {"code":"%s","password":"%s"}
                """.formatted(code.get(), PASSWORD);
        mvc.perform(as(json(put(linked + "/password"), activation), tenant, tutorToken))
                .andExpect(status().isNoContent());
        mvc.perform(as(json(put(linked + "/password"), activation), tenant, tutorToken))
                .andExpect(status().isBadRequest());
        var response = mvc.perform(json(post(endpoint + "/login"), login)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT")).andReturn().getResponse();
        String studentToken = com.jayway.jsonpath.JsonPath.read(response.getContentAsString(), "$.token");
        mvc.perform(as(get(posts), tenant, studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mvc.perform(as(get(endpoint + "/profile"), tenant, studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(""));
        String personalEmail = "alumna@example.invalid";
        mvc.perform(as(json(post(endpoint + "/profile/email/code"),
                "{\"email\":\"" + personalEmail + "\"}"), tenant, studentToken)).andExpect(status().isNoContent());
        mvc.perform(as(json(put(endpoint + "/profile/email"), """
                {"email":"%s","code":"%s"}
                """.formatted(personalEmail, code.get())), tenant, studentToken)).andExpect(status().isNoContent());
        mvc.perform(as(get(endpoint + "/profile"), tenant, studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(personalEmail));
        verifyCampusDeliveries(mvc, tenant, teacherToken, studentToken, tutorToken, studentId, roomName, year,
                posts.replace("/posts", ""));
        verifyCalendarAttendance(mvc, tenant, directorToken, teacherToken, studentToken, tutorToken,
                teacherId, roomId, subjectId, studentId);
        verifyFees(mvc, tenant, directorToken, tutorToken, studentId);
        verifyGradebook(mvc, tenant, directorToken, teacherToken, studentToken, tutorToken, roomId, subjectId, studentId, year);
        jdbc.update("DELETE FROM student_tutors WHERE student_id=?", studentId);
        mvc.perform(as(get(posts), tenant, studentToken)).andExpect(status().isUnauthorized());
    }

    private String reviewed(MockMvc mvc,String tenant,String token,String course,String pupil) throws Exception {
        String body=mvc.perform(as(get(course+"/drafts"),tenant,token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        java.util.List<String> stamps=com.jayway.jsonpath.JsonPath.read(body,
                pupil==null ? "$[*].fingerprint" : "$[?(@.student.id == '"+pupil+"')].fingerprint");
        assertEquals(1,stamps.size());
        String target=pupil==null ? "\"revision\":0,\"closed\":true" : "\"studentId\":\""+pupil+"\"";
        return "{"+target+",\"fingerprints\":[\""+stamps.getFirst()+"\"]}";
    }

    private void verifyGradebook(MockMvc mvc, String tenant, String director, String teacher, String student,
            String tutor, String room, String subject, String pupil, int year) throws Exception {
        String root = "/api/v1/gradebook";
        String adminEmail = "boletines@example.invalid";
        createStaff(mvc,tenant,director,adminEmail,"ADMINISTRATIVE","30111421");
        String admin = activateTestLogin(tenant,adminEmail,"30111421");
        String termDates = """
                {"name":"Primer trimestre","startsOn":"%d-03-01","endsOn":"%d-05-31"}
                """.formatted(year,year);
        mvc.perform(as(json(post(root+"/periods"),termDates),tenant,teacher)).andExpect(status().isForbidden());
        var periodResponse = mvc.perform(as(json(post(root+"/periods"),termDates),tenant,admin))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String period = com.jayway.jsonpath.JsonPath.read(periodResponse.getContentAsString(),"$.id");
        String course = root + "/periods/" + period + "/rooms/" + room + "/MANANA";
        String sheet = course + "/subjects/" + subject;
        String cards = root + "/published?studentId=" + pupil;
        String other = jdbc.queryForObject("SELECT id FROM students WHERE tenant_id=? AND id<>?",String.class,tenant,pupil);
        mvc.perform(as(get(root),tenant,teacher)).andExpect(status().isOk())
                .andExpect(jsonPath("$.sections[0].subjectId").value(subject));
        mvc.perform(as(get(sheet.replace("/MANANA/","/TARDE/")),tenant,teacher)).andExpect(status().isNotFound());
        mvc.perform(as(get(cards),tenant,student)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(as(get(course+"/drafts"),tenant,tutor)).andExpect(status().isForbidden());
        mvc.perform(as(get(root+"/published?studentId="+other),tenant,tutor)).andExpect(status().isNotFound());

        String evaluationBody = """
                {"title":"Prueba de fracciones","date":"%d-04-10"}
                """.formatted(year);
        var examResponse = mvc.perform(as(json(post(sheet+"/evaluations"),evaluationBody),tenant,teacher))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String exam = com.jayway.jsonpath.JsonPath.read(examResponse.getContentAsString(),"$.id");
        String scores = sheet + "/evaluations/" + exam + "/notes";
        var task = jdbc.queryForObject("""
                SELECT p.id FROM classroom_forum_posts p JOIN classroom_forum_submissions d ON d.post_id=p.id
                WHERE p.tenant_id=? AND d.student_id=? AND d.grade IS NOT NULL
                """,String.class,tenant,pupil);
        mvc.perform(as(json(post(sheet+"/evaluations"),"""
                {"taskId":"%s","date":"%d-04-20"}
                """.formatted(task,year)),tenant,teacher)).andExpect(status().isCreated());
        mvc.perform(as(json(post(sheet+"/evaluations"),"""
                {"title":"Evaluación sin corregir","date":"%d-05-09"}
                """.formatted(year)),tenant,teacher)).andExpect(status().isCreated());
        String notes = """
                [{"studentId":"%s","previous":"","grade":7}]
                """.formatted(pupil);
        mvc.perform(as(json(put(scores),notes),tenant,admin)).andExpect(status().isForbidden());
        mvc.perform(as(json(put(scores),notes),tenant,teacher)).andExpect(status().isNoContent());
        mvc.perform(as(json(put(sheet+"/remark"),"""
                {"studentId":"%s","previous":"","remark":"Buen trabajo durante el período."}
                """.formatted(pupil)),tenant,teacher)).andExpect(status().isNoContent());
        mvc.perform(as(json(put(scores),notes.replace("7}","5}")),tenant,teacher)).andExpect(status().isConflict());
        mvc.perform(as(json(put(sheet+"/remark"),"""
                {"studentId":"%s","previous":"","remark":"Edición desactualizada"}
                """.formatted(pupil)),tenant,teacher)).andExpect(status().isConflict());
        String preceptor = auth.login(tenant,"preceptor@example.invalid",PASSWORD).token();
        mvc.perform(as(get(course+"/progress"),tenant,preceptor)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].graded").value(2));
        mvc.perform(as(get(sheet),tenant,preceptor)).andExpect(status().isForbidden());
        mvc.perform(as(get(course+"/drafts"),tenant,admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.student.id == '%s')].subjects[0].average".formatted(pupil))
                        .value(org.hamcrest.Matchers.contains(7.75)))
                .andExpect(jsonPath("$[?(@.student.id == '%s')].subjects[0].pending".formatted(pupil))
                        .value(org.hamcrest.Matchers.contains(1)));
        String publish = reviewed(mvc,tenant,admin,course,pupil);
        mvc.perform(as(json(post(course+"/publish"),publish),tenant,teacher)).andExpect(status().isForbidden());
        mvc.perform(as(json(post(course+"/publish"),"{}"),tenant,admin)).andExpect(status().isBadRequest());
        mvc.perform(as(get(cards),tenant,student)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(as(json(post(course+"/publish"),publish),tenant,admin)).andExpect(status().isCreated())
                .andExpect(content().string("1"));
        mvc.perform(as(get(cards),tenant,tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].version").value(1))
                .andExpect(jsonPath("$[0].subjects[0].average").value(7.75))
                .andExpect(jsonPath("$[0].subjects[0].remark").value("Buen trabajo durante el período."))
                .andExpect(jsonPath("$[0].subjects[0].assessments.length()").value(3));
        publish = reviewed(mvc,tenant,director,course,pupil);
        mvc.perform(as(json(put(scores),notes.replace("7}","9}").replace("\"\"","\"7\"")),tenant,teacher)).andExpect(status().isNoContent());
        mvc.perform(as(get(cards),tenant,student)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subjects[0].average").value(7.75));
        mvc.perform(as(json(post(course+"/publish"),publish),tenant,director)).andExpect(status().isConflict());
        publish = reviewed(mvc,tenant,director,course,pupil);
        mvc.perform(as(json(post(course+"/publish"),publish),tenant,director)).andExpect(status().isCreated());
        mvc.perform(as(get(cards),tenant,student)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].version").value(2))
                .andExpect(jsonPath("$[0].subjects[0].average").value(8.75));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM report_cards WHERE period_id=? AND student_id=?",
                Integer.class,period,pupil));
        String newRoom = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO institution_classrooms_config(id,tenant_id,name,minimum_age,shift)
                VALUES (?,?,'Curso de traslado',15,'MANANA')
                """,newRoom,tenant);
        jdbc.update("""
                INSERT INTO staff_assignments (id,staff_id,tenant_id,subject,classroom,shift)
                SELECT UUID(),a.staff_id,a.tenant_id,a.subject,'Curso de traslado','MANANA'
                FROM staff_assignments a WHERE a.tenant_id=? AND a.subject='Matemática' LIMIT 1
                """,tenant);
        jdbc.update("UPDATE students SET classroom='Curso de traslado' WHERE tenant_id=? AND id=?",tenant,pupil);
        entityManager.clear();
        String transferred = course.replace(room,newRoom);
        mvc.perform(as(get(transferred + "/drafts"),tenant,admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subjects[0].average").value(8.75));
        publish = reviewed(mvc,tenant,admin,transferred,pupil);
        mvc.perform(as(json(post(transferred + "/publish"),publish),tenant,admin))
                .andExpect(status().isCreated());
        mvc.perform(as(get(cards),tenant,student)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].version").value(3))
                .andExpect(jsonPath("$[0].subjects[0].average").value(8.75));
        String endpoint = course + "/closure";
        String close = "{\"revision\":0,\"closed\":true}";
        mvc.perform(as(json(put(endpoint),close),tenant,teacher)).andExpect(status().isForbidden());
        mvc.perform(as(json(put(endpoint),close),tenant,admin)).andExpect(status().isConflict());
        jdbc.update("DELETE FROM gradebook_evaluations WHERE period_id=? AND title=?",period,"Evaluación sin corregir");
        jdbc.update("UPDATE students SET classroom=NULL WHERE tenant_id=? AND id=?",tenant,other);
        jdbc.update("UPDATE students SET classroom=(SELECT name FROM institution_classrooms_config WHERE id=?) WHERE id=?",room,pupil);
        entityManager.clear();
        close = reviewed(mvc,tenant,admin,course,null);
        mvc.perform(as(json(put(endpoint),close),tenant,admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.closed").value(true));
        mvc.perform(as(get(cards),tenant,student)).andExpect(status().isOk()).andExpect(jsonPath("$[0].definitive").value(true));
        jdbc.update("UPDATE students SET classroom='Curso de traslado' WHERE id=?",pupil);
        entityManager.clear();
        mvc.perform(as(json(post(transferred+"/publish"),publish),tenant,admin)).andExpect(status().isConflict());
        mvc.perform(as(get(course+"/drafts"),tenant,admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].student.id").value(pupil));
        jdbc.update("UPDATE students SET classroom=(SELECT name FROM institution_classrooms_config WHERE id=?) WHERE id=?",room,pupil);
        entityManager.clear();
        mvc.perform(as(json(put(scores),notes),tenant,teacher)).andExpect(status().isConflict());
        mvc.perform(as(json(post(course+"/publish"),publish),tenant,director)).andExpect(status().isConflict());
        mvc.perform(as(json(put(endpoint),close),tenant,director)).andExpect(status().isConflict());
        mvc.perform(as(json(put(endpoint),"{\"revision\":1,\"closed\":false}"),tenant,admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(put(endpoint),"{\"revision\":1,\"closed\":false,\"reason\":\"Corrección autorizada\"}"),tenant,director))
                .andExpect(status().isOk()).andExpect(jsonPath("$.closed").value(false));
        mvc.perform(as(json(put(scores),notes.replace("\"\"","\"9\"")),tenant,teacher)).andExpect(status().isNoContent());
    }

    private void verifyFees(MockMvc mvc, String tenant, String director, String tutor, String studentId) throws Exception {
        String endpoint = "/api/v1/students/" + studentId + "/fees";
        mvc.perform(as(get("/api/v1/institution/profile"), tenant, director)).andExpect(status().isOk());
        entityManager.flush();
        mvc.perform(as(get(endpoint), tenant, tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(11))
                .andExpect(jsonPath("$[0].monthNumber").value(0))
                .andExpect(jsonPath("$[1].monthNumber").value(3));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM student_fees WHERE student_id=?", Integer.class, studentId));
        mvc.perform(as(get(endpoint), tenant, director)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(11));
        entityManager.flush();
        String payments = endpoint + "/payments";
        String changes = """
                [{"monthNumber":0,"paid":true,"revision":0},{"monthNumber":3,"paid":true,"revision":0}]
                """;
        mvc.perform(as(json(put(payments), changes), tenant, tutor)).andExpect(status().isForbidden());
        mvc.perform(as(json(put(payments), changes), tenant, director)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PAID")).andExpect(jsonPath("$[1].status").value("PAID"));
        entityManager.flush();
        var paymentTime = jdbc.queryForObject("SELECT payment_date FROM student_fees WHERE student_id=? AND month_number=3",
                java.time.LocalDateTime.class, studentId);
        mvc.perform(as(json(put(payments), changes), tenant, director)).andExpect(status().isConflict());
        entityManager.flush();
        assertEquals(paymentTime, jdbc.queryForObject("SELECT payment_date FROM student_fees WHERE student_id=? AND month_number=3",
                java.time.LocalDateTime.class, studentId));
        mvc.perform(as(json(put(payments), """
                [{"monthNumber":0,"paid":false},{"monthNumber":1,"paid":true}]
                """), tenant, director)).andExpect(status().isBadRequest());
        mvc.perform(as(get(endpoint), tenant, tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PAID"));
        jdbc.update("UPDATE student_fees SET status='PENDING',due_date=? WHERE student_id=? AND month_number=4",
                LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires")).minusDays(1), studentId);
        jdbc.update("UPDATE student_fees SET due_date=? WHERE student_id=? AND month_number=3",
                LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires")).minusDays(1), studentId);
        jdbc.update("DELETE FROM student_fees WHERE student_id=? AND month_number=5", studentId);
        entityManager.clear();
        mvc.perform(as(get(endpoint), tenant, tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(11)).andExpect(jsonPath("$[2].status").value("OVERDUE"));
        assertEquals(10, jdbc.queryForObject("SELECT COUNT(*) FROM student_fees WHERE student_id=?", Integer.class, studentId));
        mvc.perform(as(json(put(payments), """
                [{"monthNumber":3,"paid":false,"revision":1}]
                """), tenant, director)).andExpect(status().isOk())
                .andExpect(jsonPath("$[1].status").value("OVERDUE"))
                .andExpect(jsonPath("$[1].paymentDate").doesNotExist());
    }

    private void verifyCalendarAttendance(MockMvc mvc, String tenant, String director, String teacher,
            String student, String tutor, String teacherId, String room, String subject, String pupil) throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"))
                .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
        String schedules = "/api/v1/class-schedules";
        mvc.perform(as(get(schedules + "/options").param("classroomId", room), tenant, director))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].teacherId").value(teacherId));
        var response = mvc.perform(as(json(post(schedules), """
                {"classroomId":"%s","subjectId":"%s","teacherId":"%s","dayOfWeek":1,"startTime":"08:00","endTime":"09:00"}
                """.formatted(room,subject,teacherId)),tenant,director)).andExpect(status().isOk()).andReturn().getResponse();
        String schedule = com.jayway.jsonpath.JsonPath.read(response.getContentAsString(),"$.id");
        mvc.perform(as(get(schedules), tenant, student)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].subject").value("Matemática"));
        for (String reader : java.util.List.of(teacher, student, tutor)) {
            mvc.perform(as(get(schedules), tenant, reader)).andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].teacherId").value(teacherId));
            mvc.perform(as(json(post(schedules), "{}"), tenant, reader)).andExpect(status().isForbidden());
        }
        String otherSchedule = UUID.randomUUID().toString();
        jdbc.update("""
            INSERT INTO class_schedules(id,tenant_id,classroom_id,teacher_id,subject_id,subject,teacher_name,
               day_of_week,start_time,end_time,valid_from,valid_until)
            SELECT ?,tenant_id,classroom_id,UUID(),subject_id,subject,teacher_name,
               2,start_time,end_time,valid_from,valid_until FROM class_schedules WHERE id=?
            """,otherSchedule,schedule);
        mvc.perform(as(get(schedules),tenant,teacher)).andExpect(jsonPath("$.length()").value(1));
        for (String reader : java.util.List.of(student,tutor))
            mvc.perform(as(get(schedules),tenant,reader)).andExpect(jsonPath("$.length()").value(2));
        jdbc.update("DELETE FROM class_schedules WHERE id=?",otherSchedule);
        LocalDate classDate = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"))
                .with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY));
        String exception = schedules + "/" + schedule + "/exceptions/" + classDate;
        mvc.perform(as(json(put(exception),"""
                {"startTime":"10:00","endTime":"11:00"}
                """),tenant,director)).andExpect(status().isOk());
        mvc.perform(as(json(post(schedules),"""
                {"classroomId":"%s","subjectId":"%s","teacherId":"%s","dayOfWeek":1,"startTime":"10:30","endTime":"11:30"}
                """.formatted(room,subject,teacherId)),tenant,director)).andExpect(status().isConflict());
        mvc.perform(as(json(put(exception), "{}"),tenant,teacher)).andExpect(status().isForbidden());
        mvc.perform(as(json(put(exception), "{}"),tenant,director)).andExpect(status().isOk());
        mvc.perform(as(get(schedules + "/exceptions"),tenant,tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].scheduleId").value(schedule));
        mvc.perform(as(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(exception),tenant,director))
                .andExpect(status().isOk());
        mvc.perform(as(get(schedules + "/exceptions"),tenant,tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        LocalDate effective = LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        entityManager.flush();
        jdbc.update("UPDATE class_schedules SET valid_from=? WHERE id=?",effective.minusDays(7),schedule);
        entityManager.clear();
        var modified = mvc.perform(as(json(put(schedules + "/" + schedule),"""
                {"classroomId":"%s","subjectId":"%s","teacherId":"%s","dayOfWeek":1,"startTime":"09:00","endTime":"10:00"}
                """.formatted(room,subject,teacherId)),tenant,director)).andExpect(status().isOk())
                .andExpect(jsonPath("$.validFrom").value(effective.toString())).andReturn().getResponse();
        String newVersion = com.jayway.jsonpath.JsonPath.read(modified.getContentAsString(),"$.id");
        assertFalse(schedule.equals(newVersion));
        entityManager.flush();
        assertEquals(effective,jdbc.queryForObject("SELECT valid_until FROM class_schedules WHERE id=?",LocalDate.class,schedule));
        assertEquals(java.time.LocalTime.of(8,0),
                jdbc.queryForObject("SELECT start_time FROM class_schedules WHERE id=?",java.time.LocalTime.class,schedule));
        mvc.perform(as(get("/api/v1/calendar/deadlines"),tenant,student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        String attendance = "/api/v1/attendance";
        String dayQuery = "?roomId=" + room + "&shift=MANANA&date=" + date;
        String monthQuery = "?roomId=" + room + "&shift=MANANA&month=" + date + "&studentId=" + pupil;
        mvc.perform(as(json(put(attendance + "/policy"),"""
                {"limitUnits":20,"countExcused":false}
                """),tenant,director)).andExpect(status().isOk());
        String half = """
                {"revision":0,"marks":[{"studentId":"%s","units":1,"excused":true},{"studentId":"%s","units":0,"excused":false}]}
                """;
        String other = jdbc.queryForObject("""
                SELECT id FROM students WHERE tenant_id=? AND id<>? AND status='ACTIVE'
                """,String.class,tenant,pupil);
        jdbc.update("UPDATE academic_enrollment_history SET starts_on=? WHERE tenant_id=? AND student_id=?",
                date,tenant,pupil);
        jdbc.update("UPDATE academic_enrollment_history SET starts_on=? WHERE tenant_id=? AND student_id=?",
                date.plusDays(1),tenant,other);
        mvc.perform(as(get(attendance + "/day" + dayQuery),tenant,director)).andExpect(status().isOk())
                .andExpect(jsonPath("$.students.length()").value(1)).andExpect(jsonPath("$.students[0].id").value(pupil));
        jdbc.update("UPDATE academic_enrollment_history SET starts_on=? WHERE tenant_id=? AND student_id=?",
                date,tenant,other);
        mvc.perform(as(json(put(attendance + "/day" + dayQuery),half.formatted(pupil,other)),tenant,teacher))
                .andExpect(status().isForbidden());
        String preceptorEmail = "preceptor@example.invalid";
        createStaff(mvc,tenant,director,preceptorEmail,"PRECEPTOR","30111408");
        String preceptor = activateTestLogin(tenant,preceptorEmail,"30111408");
        mvc.perform(as(json(put(attendance + "/day" + dayQuery),half.formatted(pupil,other)),tenant,preceptor))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(1));
        mvc.perform(as(get(attendance + "/month" + monthQuery),tenant,student)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUnits").value(0)).andExpect(jsonPath("$.excusedUnits").value(1))
                .andExpect(jsonPath("$.policy.limitUnits").value(20));
        mvc.perform(as(get(attendance + "/month" + monthQuery.replace(pupil,other)),tenant,tutor))
                .andExpect(status().isNotFound());
        mvc.perform(as(json(put(attendance + "/day" + dayQuery),"""
                {"revision":1,"marks":[{"studentId":"%s","units":2,"excused":false},{"studentId":"%s","units":0,"excused":false}]}
                """.formatted(pupil,other)),tenant,director)).andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2));
        mvc.perform(as(get(attendance + "/month" + monthQuery),tenant,tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUnits").value(2));
        LocalDate archivedDate = date.minusYears(1);
        String archive = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO attendance_days (id,tenant_id,classroom_id,academic_year,shift,class_date,revision)
                VALUES (?,?,?,?,'MANANA',?,1)
                """,archive,tenant,room,archivedDate.getYear(),archivedDate);
        jdbc.update("INSERT INTO attendance_marks (day_id,student_id,units,excused) VALUES (?,?,1,FALSE)",archive,pupil);
        mvc.perform(as(get(attendance),tenant,tutor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.years[1]").value(archivedDate.getYear()));
        mvc.perform(as(get(attendance + "/month" + monthQuery.replace(date.toString(),archivedDate.toString())),tenant,tutor))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalUnits").value(1));
        mvc.perform(as(get(attendance + "/month" + monthQuery.replace(date.toString(),archivedDate.toString())),tenant,teacher))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(put(attendance + "/day" + dayQuery),half.formatted(pupil,other)),tenant,preceptor))
                .andExpect(status().isConflict());
        assertEquals(3, jdbc.queryForObject("""
                SELECT COUNT(*) FROM attendance_changes c JOIN attendance_days d ON d.id=c.day_id WHERE d.tenant_id=?
                """,Integer.class,tenant));
        String destination = UUID.randomUUID().toString();
        String remaining = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO institution_classrooms_config (id,tenant_id,name,minimum_age,shift)
                VALUES (?,?,'Curso de asistencia trasladada',6,'MANANA')
                """,destination,tenant);
        jdbc.update("UPDATE students SET classroom='Curso de asistencia trasladada' WHERE tenant_id=? AND id=?",tenant,pupil);
        jdbc.update("""
                INSERT INTO students(id,tenant_id,first_name,last_name,document_number,birth_date,
                                     academic_year,classroom,student_shift,legajo_number)
                SELECT ?,tenant_id,'Estudiante','Pendiente','89121309',birth_date,academic_year,classroom,student_shift,'0003'
                FROM students WHERE id=?
                """,remaining,pupil);
        jdbc.update("UPDATE academic_enrollment_history SET starts_on=? WHERE classroom_id=? AND student_id IN (?,?)",
                date,destination,pupil,remaining);
        String transferredDay = dayQuery.replace(room,destination);
        mvc.perform(as(get(attendance+"/day"+transferredDay),tenant,preceptor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.students.length()").value(1))
                .andExpect(jsonPath("$.students[0].id").value(remaining))
                .andExpect(jsonPath("$.registeredElsewhere[0].id").value(pupil));
        mvc.perform(as(json(put(attendance+"/day"+transferredDay),"""
                {"revision":0,"marks":[{"studentId":"%s","units":0,"excused":false}]}
                """.formatted(remaining)),tenant,preceptor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.registeredElsewhere[0].id").value(pupil));
        jdbc.update("DELETE FROM attendance_days WHERE tenant_id=? AND classroom_id=?",tenant,destination);
        jdbc.update("DELETE FROM students WHERE id=?",remaining);
        jdbc.update("UPDATE students SET classroom=(SELECT name FROM institution_classrooms_config WHERE id=?) WHERE id=?",
                room,pupil);
        entityManager.clear();
        var eventResponse = mvc.perform(as(json(post("/api/v1/calendar/events"), """
                {"title":"Jornada especial","date":"%s","category":"ACTIVIDAD","section":"GENERAL"}
                """.formatted(date)),tenant,director)).andExpect(status().isOk()).andReturn().getResponse();
        String eventId = com.jayway.jsonpath.JsonPath.read(eventResponse.getContentAsString(), "$.id");
        mvc.perform(as(json(put("/api/v1/calendar/events/" + eventId), """
                {"title":"Jornada sin clases","date":"%s","category":"SIN_CLASES","section":"GENERAL"}
                """.formatted(date)),tenant,director)).andExpect(status().isOk());
        entityManager.flush();
        mvc.perform(as(json(put(attendance + "/day" + dayQuery),half.formatted(pupil,other).replace("\"revision\":0","\"revision\":2")),
                tenant,preceptor)).andExpect(status().isBadRequest());
    }

    private void verifyCampusDeliveries(MockMvc mvc, String tenant, String teacherToken, String studentToken,
            String tutorToken, String studentId, String roomName, int year, String space) throws Exception {
        var root = mvc.perform(as(json(post(space + "/folders"), """
                {"name":"Unidad 1"}
                """), tenant, teacherToken)).andExpect(status().isCreated()).andReturn().getResponse();
        String parent = com.jayway.jsonpath.JsonPath.read(root.getContentAsString(), "$.id");
        var child = mvc.perform(as(json(post(space + "/folders"), """
                {"name":"Práctica","parentId":"%s"}
                """.formatted(parent)), tenant, teacherToken)).andExpect(status().isCreated()).andReturn().getResponse();
        String folder = com.jayway.jsonpath.JsonPath.read(child.getContentAsString(), "$.id");
        mvc.perform(as(json(post(space + "/folders"), """
                {"name":"Carpeta inválida","parentId":"sin-acceso"}
                """), tenant, teacherToken)).andExpect(status().isNotFound());
        String material = """
                {"folderId":"%s","kind":"TASK","title":"Práctica de fracciones",
                 "resourceUrl":"https://example.com/guia","dueDate":"2099-03-10"}
                """.formatted(folder);
        var guide = new MockMultipartFile("file", "guia.txt", "text/plain", "Consigna".getBytes(StandardCharsets.UTF_8));
        mvc.perform(as(multipart(space + "/materials").file(campusData(material)), tenant, studentToken))
                .andExpect(status().isForbidden());
        mvc.perform(as(multipart(space + "/materials").file(campusData(material)), tenant, tutorToken))
                .andExpect(status().isForbidden());
        mvc.perform(as(multipart(space + "/materials").file(campusData(material)),
                tenant, auth.login(tenant, PRINCIPAL_EMAIL, PASSWORD).token())).andExpect(status().isForbidden());
        mvc.perform(as(multipart(space.substring(0,space.lastIndexOf('/')+1) + "no-asignada/materials")
                .file(campusData(material)), tenant, teacherToken)).andExpect(status().isNotFound());
        mvc.perform(as(multipart(space + "/materials").file(campusData(material)).file(guide), tenant, teacherToken))
                .andExpect(status().isCreated());
        mvc.perform(as(multipart(space + "/materials").file(campusData("""
                {"kind":"CONTENT","title":"Material","resourceUrl":"javascript:alert(1)"}
                """)), tenant, teacherToken)).andExpect(status().isBadRequest());
        mvc.perform(as(multipart(space + "/materials").file(campusData("""
                {"folderId":"%s","kind":"CONTENT","title":"Material","body":"Apuntes"}
                """.formatted(folder))), tenant, teacherToken)).andExpect(status().isCreated());
        var board = mvc.perform(as(get(space + "/board"), tenant, studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.folders.length()").value(2))
                .andExpect(jsonPath("$.materials.length()").value(4)).andReturn().getResponse();
        var tasks = com.jayway.jsonpath.JsonPath.<List<String>>read(board.getContentAsString(),
                "$.materials[?(@.fileName == 'guia.txt')].id");
        String task = tasks.getFirst();
        String target = space + "/materials/" + task;
        String submission = target + "/submissions/" + studentId;
        mvc.perform(as(get(target + "/file"), tenant, studentToken)).andExpect(status().isOk())
                .andExpect(content().bytes(guide.getBytes()));
        mvc.perform(as(get(target + "/submissions"), tenant, tutorToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        mvc.perform(as(multipart(HttpMethod.PUT, target + "/submission").file(campusData("""
                {"body":"Primera entrega"}
                """)), tenant, studentToken)).andExpect(status().isNoContent());
        mvc.perform(as(get(target + "/submissions"), tenant, studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("SUBMITTED"));

        String other = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO students(id, tenant_id, first_name, last_name, document_number, birth_date,
                                     academic_year, classroom, student_shift, legajo_number)
                SELECT ?, tenant_id, 'Otro', 'Alumno', '89121301', birth_date, ?, ?, 'MANANA','0002'
                FROM students WHERE id = ?
                """, other, year, roomName, studentId);
        jdbc.update("DELETE FROM classroom_forum_submissions WHERE post_id = ? AND student_id = ?", task, studentId);
        jdbc.update("UPDATE classroom_forum_posts SET due_date = ? WHERE id = ?",
                LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires")).minusDays(1), task);
        mvc.perform(as(get(target + "/submissions"), tenant, studentToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("MISSING"));
        var answer = new MockMultipartFile("file", "entrega.txt", "text/plain", "Respuesta".getBytes(StandardCharsets.UTF_8));
        mvc.perform(as(multipart(HttpMethod.PUT, target + "/submission").file(campusData("{}")).file(answer),
                tenant, studentToken)).andExpect(status().isNoContent());
        mvc.perform(as(get(submission + "/file"), tenant, tutorToken)).andExpect(status().isOk())
                .andExpect(content().bytes(answer.getBytes()));
        mvc.perform(as(get(target + "/submissions/" + other + "/file"), tenant, studentToken)).andExpect(status().isNotFound());
        mvc.perform(as(get(target + "/submissions"), tenant, teacherToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        String visible = mvc.perform(as(get(target+"/submissions"),tenant,studentToken))
                .andReturn().getResponse().getContentAsString();
        String timestamp = com.jayway.jsonpath.JsonPath.read(visible,"$[0].submittedAt");
        String feedback = """
                {"grade":8.5,"feedback":"Bien resuelto","submittedAt":"%s"}
                """.formatted(timestamp);
        mvc.perform(as(multipart(HttpMethod.PUT, target + "/submission").file(campusData("{}")).file(answer),
                tenant, studentToken)).andExpect(status().isConflict());
        mvc.perform(as(json(put(submission+"/review"),feedback.replace(timestamp,"2020-01-01T00:00:00Z")),tenant,teacherToken))
                .andExpect(status().isConflict());
        mvc.perform(as(json(put(submission + "/review"), feedback), tenant, tutorToken)).andExpect(status().isForbidden());
        mvc.perform(as(json(put(submission + "/review"), feedback), tenant, teacherToken)).andExpect(status().isNoContent());
        mvc.perform(as(json(put(submission + "/review"), feedback), tenant, teacherToken)).andExpect(status().isConflict());
        mvc.perform(as(get(target + "/submissions"), tenant, tutorToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("LATE"))
                .andExpect(jsonPath("$[0].grade").value(8.5))
                .andExpect(jsonPath("$[0].feedback").value("Bien resuelto"));
        mvc.perform(as(multipart(HttpMethod.PUT, target + "/submission").file(campusData("{}")).file(answer),
                tenant, studentToken)).andExpect(status().isConflict());
    }

    private MockMultipartFile campusData(String json) {
        return new MockMultipartFile("data", "", "application/json", json.getBytes(StandardCharsets.UTF_8));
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
    @Transactional
    void contactEmailIsUniquePerSchoolAndSessionsCannotCrossSchools() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(web).apply(springSecurity()).build();
        String primary = createSchoolForEmailTest(EducationLevel.PRIMARIA);
        String secondary = createSchoolForEmailTest(EducationLevel.SECUNDARIA);
        String sharedEmail = "familia@example.invalid";
        String primaryDni = "30111401";
        String secondaryDni = "30111402";
        String primaryDirector = auth.login(primary, PRINCIPAL_EMAIL, PASSWORD).token();
        String secondaryDirector = auth.login(secondary, PRINCIPAL_EMAIL, PASSWORD).token();
        mvc.perform(as(json(post("/api/v1/tutors"), tutor(sharedEmail, primaryDni)), primary, primaryDirector))
                .andExpect(status().isOk());
        mvc.perform(as(json(post("/api/v1/tutors"), tutor(sharedEmail, secondaryDni)), secondary, secondaryDirector))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/v1/auth/login"), login(secondary, sharedEmail, primaryDni)))
                .andExpect(status().isUnauthorized());
        var primaryLogin = mvc.perform(json(post("/api/v1/auth/login"),
                        login(primary, " FAMILIA@EXAMPLE.INVALID ", primaryDni)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.institutionId").value(primary))
                .andReturn().getResponse();
        mvc.perform(json(post("/api/v1/auth/login"), login(secondary, sharedEmail, secondaryDni)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.institutionId").value(secondary));
        String primaryToken = com.jayway.jsonpath.JsonPath.read(primaryLogin.getContentAsString(), "$.token");
        mvc.perform(as(get("/api/v1/auth/me"), primary, primaryToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.institutionId").value(primary));
        mvc.perform(as(get("/api/v1/auth/me"), secondary, primaryToken)).andExpect(status().isUnauthorized());

        String teacherEmail = "docente-correo@example.invalid";
        createStaff(mvc, primary, primaryDirector, teacherEmail, "TEACHER", "30111405");
        mvc.perform(as(json(post("/api/v1/tutors"),
                        tutor(" DOCENTE-CORREO@EXAMPLE.INVALID ", "30111406")), primary, primaryDirector))
                .andExpect(status().isConflict());
        String repeatedEmail = " FAMILIA@EXAMPLE.INVALID ";
        mvc.perform(as(json(post("/api/v1/tutors"), tutor(repeatedEmail, "30111403")), primary, primaryDirector))
                .andExpect(status().isConflict());
        mvc.perform(as(json(post(STAFF), staff(repeatedEmail, "TEACHER", "30111404")), primary, primaryDirector))
                .andExpect(status().isConflict());
    }

    private String createSchoolForEmailTest(EducationLevel level) {
        String tenant = UUID.randomUUID().toString();
        var school = new TenantJpaEntity();
        school.setId(tenant);
        school.setName("Escuela de prueba de correos");
        school.setSlug("correo-" + tenant);
        school.setEducationLevel(level);
        tenants.saveAndFlush(school);
        var account = new AuthUser();
        account.id = UUID.randomUUID().toString();
        account.tenantId = tenant;
        account.email = PRINCIPAL_EMAIL;
        account.passwordHash = passwords.encode(PASSWORD);
        account.role = Rol.DIRECTOR;
        account.mustChangePassword = false;
        users.saveAndFlush(account);
        return tenant;
    }

    private static String tutor(String email, String dni) {
        return """
                {"firstName":"María","lastName":"Prueba","documentNumber":"%s","relationship":"MADRE","email":"%s"}
                """.formatted(dni, email);
    }

    private static String login(String tenant, String email, String password) {
        return """
                {"institutionId":"%s","email":"%s","password":"%s"}
                """.formatted(tenant, email, password);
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
                    academic_year, sibling_count, siblings_in_this_school, legajo_number)
                VALUES (?, ?, 'Prueba', 'Hermanos', ?, '2022-01-01', 2026, ?, 9, UUID())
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

    private static AbstractMockHttpServletRequestBuilder<?> as(AbstractMockHttpServletRequestBuilder<?> request,
            String tenant, String token) {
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
