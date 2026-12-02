package com.educore.sge.campus;

import com.educore.sge.auth.RoleScopeService;
import com.educore.sge.shared.validation.RecordValidation;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/classroom-spaces/{year}/{room}/{subject}")
@PreAuthorize("hasAnyRole('TEACHER','DIRECTOR','ADMINISTRATIVE','PRECEPTOR','TUTOR','STUDENT')")
public class ClassroomBoardController {
    private static final ZoneId SCHOOL_ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final Set<String> FILE_EXTENSIONS = Set.of(
            "pdf", "png", "jpg", "jpeg", "webp", "txt", "docx", "xlsx", "pptx", "odt", "ods", "odp");
    private final JdbcTemplate jdbc;
    private final ClassroomForumController forum;
    private final RoleScopeService scopes;

    public ClassroomBoardController(JdbcTemplate jdbc, ClassroomForumController forum, RoleScopeService scopes) {
        this.jdbc = jdbc;
        this.forum = forum;
        this.scopes = scopes;
    }

    public record Folder(String id, String parentId, String name) {}
    public record FolderInput(String parentId, String name) {}
    public record Material(String id, String folderId, String kind, String title, String body,
                           String resourceUrl, String fileName, LocalDate dueDate, String authorName, Instant createdAt) {}
    public record MaterialInput(String folderId, String kind, String title, String body,
                                String resourceUrl, LocalDate dueDate) {}
    public record Board(List<Folder> folders, List<Material> materials) {}
    public record Delivery(String studentId, String studentName, String status, String body, String fileName,
                           Instant submittedAt, BigDecimal grade, String feedback, Instant reviewedAt) {}
    public record DeliveryInput(String body) {}
    public record Review(BigDecimal grade, String feedback) {}
    private record Attachment(String name, byte[] bytes) {}

    @GetMapping("/board")
    @Transactional(readOnly = true)
    public Board board(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
                       @PathVariable String room, @PathVariable String subject, Authentication actor) {
        forum.requireSpace(tenant, year, room, subject, actor);
        var folders = jdbc.query("""
                SELECT id, parent_id, name FROM classroom_forum_folders
                WHERE tenant_id = ? AND classroom_id = ? AND subject_id = ? AND academic_year = ?
                ORDER BY name, id
                """, (rs, row) -> new Folder(rs.getString(1), rs.getString(2), rs.getString(3)),
                tenant, room, subject, year);
        var materials = jdbc.query("""
                SELECT id, folder_id, kind, title, body, resource_url, file_name, due_date, author_name, created_at
                FROM classroom_forum_posts
                WHERE tenant_id = ? AND classroom_id = ? AND subject_id = ? AND academic_year = ?
                ORDER BY created_at DESC, id DESC
                """, (rs, row) -> new Material(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7),
                rs.getObject(8, LocalDate.class), rs.getString(9), rs.getTimestamp(10).toInstant()),
                tenant, room, subject, year);
        return new Board(folders, materials);
    }

    @PostMapping("/folders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public Folder createFolder(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
                               @PathVariable String room, @PathVariable String subject,
                               @RequestBody FolderInput input, Authentication actor) {
        forum.requireSpace(tenant, year, room, subject, actor);
        requireFolder(tenant, year, room, subject, input.parentId());
        var folder = new Folder(UUID.randomUUID().toString(), input.parentId(),
                RecordValidation.requiredText(input.name(), "Nombre de la carpeta", 100));
        jdbc.update("""
                INSERT INTO classroom_forum_folders (id, tenant_id, classroom_id, subject_id, academic_year, parent_id, name)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, folder.id(), tenant, room, subject, year, folder.parentId(), folder.name());
        return folder;
    }

    @PostMapping(value = "/materials", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public void publish(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
                        @PathVariable String room, @PathVariable String subject,
                        @RequestPart("data") MaterialInput input, @RequestPart(required = false) MultipartFile file,
                        Authentication actor) {
        forum.requireSpace(tenant, year, room, subject, actor);
        requireFolder(tenant, year, room, subject, input.folderId());
        if (input.kind() == null || !Set.of("TASK", "NOTICE", "CONTENT").contains(input.kind()))
            throw badRequest("Elegí tarea, aviso o contenido.");
        LocalDate due = input.dueDate();
        if (due != null && (!"TASK".equals(input.kind()) || due.isBefore(LocalDate.now(SCHOOL_ZONE)) || due.getYear() > 2100))
            throw badRequest("Revisá la fecha de entrega.");
        String title = RecordValidation.requiredText(input.title(), "Título", 150);
        String body = optionalText(input.body(), "Publicación", 8000);
        String link = resourceUrl(input.resourceUrl());
        Attachment attachment = readFile(file);
        if (body.isEmpty() && link.isEmpty() && attachment.name() == null)
            throw badRequest("Agregá un texto, un enlace o un archivo.");
        String author = jdbc.queryForObject("""
                SELECT CONCAT(first_name, ' ', last_name) FROM institution_staff WHERE tenant_id = ? AND id = ?
                """, String.class, tenant, scopes.teacherStaffId(actor, tenant));
        jdbc.update("""
                INSERT INTO classroom_forum_posts
                (id, tenant_id, classroom_id, subject_id, academic_year, author_name, kind, title, body, due_date,
                 folder_id, resource_url, file_name, file_data)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), tenant, room, subject, year, author, input.kind(), title, body,
                due, input.folderId(), link.isEmpty() ? null : link, attachment.name(), attachment.bytes());
    }

    @GetMapping("/materials/{post}/file")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> materialFile(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
            @PathVariable String room, @PathVariable String subject, @PathVariable String post, Authentication actor) {
        forum.requireSpace(tenant, year, room, subject, actor);
        return download(jdbc.query("""
                SELECT file_name, file_data FROM classroom_forum_posts
                WHERE id = ? AND tenant_id = ? AND classroom_id = ? AND subject_id = ? AND academic_year = ?
                  AND file_data IS NOT NULL
                """, (rs, row) -> new Attachment(rs.getString(1), rs.getBytes(2)), post, tenant, room, subject, year));
    }

    @GetMapping("/materials/{post}/submissions")
    @PreAuthorize("hasAnyRole('TEACHER','TUTOR','STUDENT')")
    @Transactional(readOnly = true)
    public List<Delivery> deliveries(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
            @PathVariable String room, @PathVariable String subject, @PathVariable String post, Authentication actor) {
        var space = forum.requireSpace(tenant, year, room, subject, actor);
        LocalDate due = requireTask(tenant, space, post, false);
        return roster(tenant, space, post, actor, null, due);
    }

    @PutMapping(value = "/materials/{post}/submission", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void submit(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
            @PathVariable String room, @PathVariable String subject, @PathVariable String post, Authentication actor,
            @RequestPart("data") DeliveryInput input, @RequestPart(required = false) MultipartFile file) {
        var space = forum.requireSpace(tenant, year, room, subject, actor);
        LocalDate due = requireTask(tenant, space, post, true);
        var delivery = roster(tenant, space, post, actor, null, due).stream().findFirst()
                .orElseThrow(ClassroomBoardController::notFound);
        if (delivery.reviewedAt() != null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La entrega ya fue corregida.");
        String body = optionalText(input.body(), "Entrega", 8000);
        Attachment attachment = readFile(file);
        if (body.isEmpty() && attachment.name() == null)
            throw badRequest("Agregá un texto o un archivo a la entrega.");
        var submittedAt = Timestamp.from(Instant.now());
        if (delivery.submittedAt() == null) {
            jdbc.update("""
                    INSERT INTO classroom_forum_submissions (post_id, student_id, body, file_name, file_data, submitted_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, post, delivery.studentId(), body, attachment.name(), attachment.bytes(), submittedAt);
        } else {
            jdbc.update("""
                    UPDATE classroom_forum_submissions SET body = ?, file_name = ?, file_data = ?, submitted_at = ?
                    WHERE post_id = ? AND student_id = ?
                    """, body, attachment.name(), attachment.bytes(), submittedAt, post, delivery.studentId());
        }
    }

    @PutMapping("/materials/{post}/submissions/{student}/review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void review(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
            @PathVariable String room, @PathVariable String subject, @PathVariable String post,
            @PathVariable String student, @RequestBody Review review, Authentication actor) {
        var space = forum.requireSpace(tenant, year, room, subject, actor);
        LocalDate due = requireTask(tenant, space, post, true);
        var delivery = roster(tenant, space, post, actor, student, due).stream().findFirst()
                .orElseThrow(ClassroomBoardController::notFound);
        if (delivery.submittedAt() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El alumno aún no hizo una entrega.");
        String feedback = optionalText(review.feedback(), "Comentario", 4000);
        BigDecimal grade = review.grade();
        if (grade != null && (grade.signum() < 0 || grade.compareTo(BigDecimal.TEN) > 0
                || grade.stripTrailingZeros().scale() > 2))
            throw badRequest("Ingresá una nota entre 0 y 10 con hasta dos decimales.");
        if (grade == null && feedback.isEmpty())
            throw badRequest("Agregá una nota o un comentario.");
        jdbc.update("""
                UPDATE classroom_forum_submissions SET grade = ?, feedback = ?, reviewed_at = ?
                WHERE post_id = ? AND student_id = ?
                """, grade, feedback.isEmpty() ? null : feedback, Timestamp.from(Instant.now()), post, student);
    }

    @GetMapping("/materials/{post}/submissions/{student}/file")
    @PreAuthorize("hasAnyRole('TEACHER','TUTOR','STUDENT')")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> deliveryFile(@RequestHeader("X-Institution-Id") String tenant, @PathVariable int year,
            @PathVariable String room, @PathVariable String subject, @PathVariable String post,
            @PathVariable String student, Authentication actor) {
        var space = forum.requireSpace(tenant, year, room, subject, actor);
        LocalDate due = requireTask(tenant, space, post, false);
        if (roster(tenant, space, post, actor, student, due).isEmpty()) throw notFound();
        return download(jdbc.query("""
                SELECT file_name, file_data FROM classroom_forum_submissions
                WHERE post_id = ? AND student_id = ? AND file_data IS NOT NULL
                """, (rs, row) -> new Attachment(rs.getString(1), rs.getBytes(2)), post, student));
    }

    private List<Delivery> roster(String tenant, ClassroomForumController.Space space, String post,
                                  Authentication actor, String student, LocalDate due) {
        String sql = """
                SELECT s.id, CONCAT(s.first_name, ' ', s.last_name), d.body, d.file_name, d.submitted_at,
                       d.grade, d.feedback, d.reviewed_at
                FROM students s
                LEFT JOIN classroom_forum_submissions d ON d.student_id = s.id AND d.post_id = ?
                WHERE s.tenant_id = ? AND s.academic_year = ? AND s.classroom = ? AND s.status = 'ACTIVE'
                  AND (? = 'AMBOS' OR s.student_shift = ?)
                """;
        var args = new java.util.ArrayList<>(List.<Object>of(post, tenant, space.academicYear(), space.classroomName(),
                space.shift(), space.shift()));
        if (scopes.is(actor, "STUDENT")) {
            sql += " AND s.id = ?";
            args.add(scopes.verifiedStudentId(actor, tenant));
        } else if (scopes.is(actor, "TUTOR")) {
            sql += " AND EXISTS (SELECT 1 FROM student_tutors st WHERE st.student_id = s.id AND st.tutor_id = ?)";
            args.add(scopes.verifiedTutorId(actor, tenant));
        }
        if (student != null) {
            sql += " AND s.id = ?";
            args.add(student);
        }
        Instant now = Instant.now();
        Instant cutoff = due == null ? null : due.plusDays(1).atStartOfDay(SCHOOL_ZONE).toInstant();
        return jdbc.query(sql + " ORDER BY s.last_name, s.first_name, s.id", (rs, row) -> {
            var submitted = rs.getTimestamp(5);
            var reviewed = rs.getTimestamp(8);
            String status;
            if (submitted == null) {
                status = cutoff != null && !now.isBefore(cutoff) ? "MISSING" : "PENDING";
            } else {
                status = cutoff != null && !submitted.toInstant().isBefore(cutoff) ? "LATE" : "SUBMITTED";
            }
            return new Delivery(rs.getString(1), rs.getString(2), status, rs.getString(3), rs.getString(4),
                    submitted == null ? null : submitted.toInstant(), rs.getBigDecimal(6), rs.getString(7),
                    reviewed == null ? null : reviewed.toInstant());
        }, args.toArray());
    }

    private void requireFolder(String tenant, int year, String room, String subject, String folder) {
        if (folder == null) return;
        if (jdbc.queryForList("""
                SELECT id FROM classroom_forum_folders
                WHERE id = ? AND tenant_id = ? AND classroom_id = ? AND subject_id = ? AND academic_year = ?
                """, String.class, folder, tenant, room, subject, year).isEmpty()) throw notFound();
    }

    private LocalDate requireTask(String tenant, ClassroomForumController.Space space, String post, boolean lock) {
        var dates = jdbc.query("""
                SELECT due_date FROM classroom_forum_posts
                WHERE id = ? AND tenant_id = ? AND classroom_id = ? AND subject_id = ? AND academic_year = ?
                  AND kind = 'TASK'
                """ + (lock ? " FOR UPDATE" : ""), (rs, row) -> rs.getObject(1, LocalDate.class),
                post, tenant, space.classroomId(), space.subjectId(), space.academicYear());
        if (dates.isEmpty()) throw notFound();
        return dates.getFirst();
    }

    private static String optionalText(String value, String field, int maxLength) {
        return value == null || value.isBlank() ? "" : RecordValidation.requiredText(value, field, maxLength);
    }

    private static String resourceUrl(String value) {
        String link = optionalText(value, "Enlace", 2048);
        if (link.isEmpty()) return link;
        try {
            var uri = URI.create(link);
            if (uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) return link;
        } catch (IllegalArgumentException ignored) {
            // The same validation message covers malformed and unsupported links.
        }
        throw badRequest("Ingresá un enlace HTTP o HTTPS válido.");
    }

    private static Attachment readFile(MultipartFile file) {
        if (file == null) return new Attachment(null, null);
        String name = file.getOriginalFilename();
        if (name == null || name.length() > 180 || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0
                || name.chars().anyMatch(Character::isISOControl) || file.isEmpty() || file.getSize() > 5 * 1024 * 1024)
            throw badRequest("Revisá el nombre del archivo y el límite de 5 MB.");
        int dot = name.lastIndexOf('.');
        if (dot < 1 || !FILE_EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT)))
            throw badRequest("Usá un PDF, imagen, documento de Office u OpenDocument, o texto.");
        try {
            return new Attachment(name, file.getBytes());
        } catch (IOException ex) {
            throw badRequest("No se pudo leer el archivo.");
        }
    }

    private static ResponseEntity<byte[]> download(List<Attachment> files) {
        if (files.isEmpty()) throw notFound();
        var file = files.getFirst();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.name(), StandardCharsets.UTF_8).build().toString())
                .body(file.bytes());
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró el elemento en este espacio.");
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
