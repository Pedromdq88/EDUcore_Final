package com.educore.sge.campus;

import com.educore.sge.auth.RoleScopeService;
import com.educore.sge.institution.infrastructure.repository.SchoolProfileJpaRepository;
import com.educore.sge.institution.infrastructure.repository.TenantJpaRepository;
import com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository;
import com.educore.sge.shared.validation.RecordValidation;
import com.educore.sge.shared.domain.EducationLevel;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/classroom-spaces")
public class ClassroomForumController {
    private final JdbcTemplate jdbc;
    private final RoleScopeService scopes;
    private final SchoolProfileJpaRepository profiles;
    private final TenantJpaRepository tenants;
    private final StudentJpaRepository students;

    public ClassroomForumController(JdbcTemplate jdbc, RoleScopeService scopes,
                                    SchoolProfileJpaRepository profiles, StudentJpaRepository students,
                                    TenantJpaRepository tenants) {
        this.jdbc = jdbc;
        this.scopes = scopes;
        this.profiles = profiles;
        this.students = students;
        this.tenants = tenants;
    }

    public record Activity(long id, int year, String roomId, String room, String shift, String subjectId,
                           String subject, String editorId, String editor, Instant at, String title, boolean deleted) {}

    private void checkHistoryLevel(String tenant) {
        var level = tenants.findById(tenant).map(school -> school.getEducationLevel()).orElse(null);
        if (level != EducationLevel.PRIMARIA && level != EducationLevel.SECUNDARIA)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    @GetMapping("/history")
    @PreAuthorize("hasRole('DIRECTOR')")
    @Transactional(readOnly = true)
    public List<Activity> history(@RequestHeader("X-Institution-Id") String tenant) {
        checkHistoryLevel(tenant);
        return jdbc.query("""
                SELECT e.id,e.academic_year,e.classroom_id,c.name,c.shift,e.subject_id,s.name,
                       e.editor_staff_id,e.editor_name,e.edited_at,
                       JSON_UNQUOTE(COALESCE(JSON_EXTRACT(e.changes_json,'$.title[1]'),
                                             JSON_EXTRACT(e.changes_json,'$.title'))),
                       COALESCE(JSON_UNQUOTE(JSON_EXTRACT(e.changes_json,'$.action'))='DELETE',0)
                FROM classroom_post_edits e
                LEFT JOIN institution_classrooms_config c ON c.id=e.classroom_id AND c.tenant_id=e.tenant_id
                LEFT JOIN academic_subjects s ON s.id=e.subject_id AND s.tenant_id=e.tenant_id
                WHERE e.tenant_id=? ORDER BY e.edited_at DESC,e.id DESC
                """, (rs,n) -> new Activity(rs.getLong(1),rs.getInt(2),rs.getString(3),rs.getString(4),
                rs.getString(5),rs.getString(6),rs.getString(7),rs.getString(8),rs.getString(9),
                rs.getTimestamp(10).toInstant(),rs.getString(11),rs.getBoolean(12)), tenant);
    }

    @GetMapping(value="/history/{id}", produces="application/json")
    @PreAuthorize("hasRole('DIRECTOR')")
    @Transactional(readOnly = true)
    public String historyDetail(@RequestHeader("X-Institution-Id") String tenant, @PathVariable long id) {
        checkHistoryLevel(tenant);
        return jdbc.queryForList("SELECT changes_json FROM classroom_post_edits WHERE tenant_id=? AND id=?",
                String.class, tenant, id).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    public record Space(String classroomId, String classroomName, String shift, String subjectId,
                        String subjectName, int academicYear, boolean canPublish) {}
    public record Publication(String id, String kind, String title, String body, LocalDate dueDate,
                              String authorName, Instant createdAt) {}
    public record PublicationRequest(String kind, String title, String body, LocalDate dueDate) {}

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('TEACHER','DIRECTOR','ADMINISTRATIVE','PRECEPTOR','TUTOR','STUDENT')")
    public List<Space> spaces(@RequestHeader("X-Institution-Id") String tenant, Authentication actor) {
        var level = tenants.findById(tenant).map(school -> school.getEducationLevel()).orElse(null);
        if (level != EducationLevel.PRIMARIA && level != EducationLevel.SECUNDARIA) return List.of();
        boolean teacher = scopes.is(actor, "TEACHER");
        String staffId = teacher ? scopes.teacherStaffId(actor, tenant) : null;
        int year = profiles.findById(tenant).map(profile -> profile.getAcademicYear()).orElse(today().getYear());
        String sql = """
                SELECT DISTINCT c.id, c.name, c.shift, s.id, s.name
                FROM staff_assignments a
                JOIN institution_staff t ON t.id = a.staff_id AND t.tenant_id = a.tenant_id
                JOIN institution_classrooms_config c ON c.tenant_id = a.tenant_id AND c.name = a.classroom
                    AND (c.shift = a.shift OR c.shift = 'AMBOS')
                JOIN academic_subjects s ON s.tenant_id = a.tenant_id AND s.name = a.subject
                WHERE a.tenant_id = ? AND t.status = 'ACTIVE' AND t.role = 'TEACHER'
                """;
        if (teacher) sql += """
                 AND t.id = ?
                 AND (c.shift <> 'AMBOS' OR EXISTS (
                     SELECT 1 FROM staff_assignments morning WHERE morning.tenant_id=a.tenant_id
                     AND morning.staff_id=t.id AND morning.classroom=a.classroom AND morning.subject=a.subject
                     AND morning.shift IN ('MANANA','AMBOS')
                 ) AND EXISTS (
                     SELECT 1 FROM staff_assignments afternoon WHERE afternoon.tenant_id=a.tenant_id
                     AND afternoon.staff_id=t.id AND afternoon.classroom=a.classroom AND afternoon.subject=a.subject
                     AND afternoon.shift IN ('TARDE','AMBOS')
                 ))
                """;
        sql += " ORDER BY c.name, c.shift, s.name";
        var found = jdbc.query(sql, (rs, row) -> new Space(rs.getString(1), rs.getString(2),
                rs.getString(3), rs.getString(4), rs.getString(5), year, teacher),
                teacher ? new Object[]{tenant, staffId} : new Object[]{tenant});
        var children = scopes.is(actor, "STUDENT")
                ? students.findById(scopes.verifiedStudentId(actor, tenant)).stream().toList()
                : scopes.is(actor, "TUTOR") ? students.findByTenantIdAndTutor(tenant, scopes.verifiedTutorId(actor, tenant)) : null;
        if (children == null) return found;
        return found.stream().filter(space -> children.stream().anyMatch(child ->
                "ACTIVE".equals(String.valueOf(child.getStatus()))
                && Integer.valueOf(year).equals(child.getAcademicYear())
                && space.classroomName().equals(child.getClassroom())
                && ("AMBOS".equals(space.shift()) || space.shift().equals(String.valueOf(child.getStudentShift())))))
                .toList();
    }

    @GetMapping("/{academicYear}/{classroomId}/{subjectId}/posts")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('TEACHER','DIRECTOR','ADMINISTRATIVE','PRECEPTOR','TUTOR','STUDENT')")
    public List<Publication> publications(@RequestHeader("X-Institution-Id") String tenant,
            @PathVariable int academicYear, @PathVariable String classroomId,
            @PathVariable String subjectId, Authentication actor) {
        Space space = requireSpace(tenant, academicYear, classroomId, subjectId, actor);
        return jdbc.query("""
                SELECT id, kind, title, body, due_date, author_name, created_at
                FROM classroom_forum_posts
                WHERE tenant_id = ? AND classroom_id = ? AND subject_id = ? AND academic_year = ?
                ORDER BY created_at DESC, id DESC
                """, (rs, row) -> new Publication(rs.getString("id"), rs.getString("kind"), rs.getString("title"),
                rs.getString("body"), rs.getObject("due_date", LocalDate.class), rs.getString("author_name"),
                rs.getTimestamp("created_at").toInstant()), tenant, classroomId, subjectId, space.academicYear());
    }

    @PostMapping("/{academicYear}/{classroomId}/{subjectId}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    @PreAuthorize("hasRole('TEACHER')")
    public void publish(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int academicYear,
            @PathVariable String classroomId,
            @PathVariable String subjectId, @RequestBody PublicationRequest request, Authentication actor) {
        Space space = requireSpace(tenant, academicYear, classroomId, subjectId, actor);
        String title = RecordValidation.requiredText(request.title(), "Título", 150);
        String body = RecordValidation.requiredText(request.body(), "Publicación", 4000);
        boolean task = "TASK".equals(request.kind());
        if (!task && !"NOTICE".equals(request.kind()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elegí tarea o aviso.");
        if (task ? request.dueDate() == null || request.dueDate().isBefore(today())
                || request.dueDate().getYear() > 2100 : request.dueDate() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revisá la fecha de entrega.");
        }
        String author = jdbc.queryForObject("""
                SELECT CONCAT(first_name, ' ', last_name) FROM institution_staff
                WHERE tenant_id = ? AND id = ?
                """, String.class, tenant, scopes.teacherStaffId(actor, tenant));
        jdbc.update("""
                INSERT INTO classroom_forum_posts
                (id, tenant_id, classroom_id, subject_id, academic_year, author_name, kind, title, body, due_date)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), tenant, classroomId, subjectId, space.academicYear(),
                author, request.kind(), title, body, request.dueDate());
    }

    Space requireSpace(String tenant, int academicYear, String classroomId, String subjectId, Authentication actor) {
        return spaces(tenant, actor).stream()
                .filter(space -> academicYear == space.academicYear() && classroomId.equals(space.classroomId())
                        && subjectId.equals(space.subjectId()))
                .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no disponible."));
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));
    }
}
