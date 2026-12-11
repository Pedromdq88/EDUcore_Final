package com.educore.sge.campus;

import com.educore.sge.auth.RoleScopeService;
import com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository;
import com.educore.sge.shared.validation.RecordValidation;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/gradebook")
@PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE','PRECEPTOR','TEACHER','TUTOR','STUDENT')")
public class GradebookController {
    private final JdbcTemplate jdbc;
    private final RoleScopeService scopes;
    private final StudentJpaRepository students;

    public GradebookController(JdbcTemplate jdbc, RoleScopeService scopes, StudentJpaRepository students) {
        this.jdbc = jdbc;
        this.scopes = scopes;
        this.students = students;
    }

    public record Person(String id, String name) {}
    public record Period(String id, String name, LocalDate startsOn, LocalDate endsOn) {}
    public record PeriodInput(String name, LocalDate startsOn, LocalDate endsOn) {}
    public record Section(String roomId, String roomName, String shift, String subjectId, String subjectName) {}
    public record Overview(int year, List<Period> periods, List<Section> sections, List<Person> students) {}
    public record Evaluation(String id, String title, LocalDate date, String taskId) {}
    public record Task(String id, String title, LocalDate dueDate) {}
    public record EvaluationInput(String title, LocalDate date, String taskId) {}
    public record NoteInput(String studentId, BigDecimal grade) {}
    public record Remark(String studentId, String remark) {}
    public record Sheet(List<Evaluation> evaluations, List<Task> tasks, List<Row> rows) {}
    public record Row(Person student, Map<String,BigDecimal> grades, String remark, BigDecimal average, int graded, int pending) {}
    public record Progress(String subject, int assessments, int graded, int expected) {}
    public record AssessmentResult(String id, String title, LocalDate date, BigDecimal grade) {}
    public record SubjectResult(String subjectId, String subject, BigDecimal average, int graded, int pending,
                                String remark, List<AssessmentResult> assessments) {}
    public record Draft(Person student, List<SubjectResult> subjects, int latestVersion) {}
    public record Report(String id, int year, String period, String student, String room, String shift,
                         int version, Instant publishedAt, List<SubjectResult> subjects) {}
    public record PublishInput(String studentId) {}
    private record Context(int year, Period period, Section section, List<Person> students) {}
    private record ReportHeader(String id, int year, String period, String student, String room, String shift,
                                int version, Instant publishedAt) {}
    private record PreviousMark(String subjectId, String subject, AssessmentResult assessment) {}

    @GetMapping
    @Transactional(readOnly = true)
    public Overview overview(@RequestHeader("X-Institution-Id") String tenant, Authentication actor) {
        int year = year(tenant);
        if (family(actor)) return new Overview(year, List.of(), List.of(), linkedStudents(tenant, actor));
        return new Overview(year, periods(tenant, year), sections(tenant, actor), List.of());
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    @Transactional
    public Period createPeriod(@RequestHeader("X-Institution-Id") String tenant, @RequestBody PeriodInput input) {
        lock(tenant);
        int year = year(tenant);
        String name = RecordValidation.requiredText(input.name(), "Nombre del período", 70);
        if (input.startsOn() == null || input.endsOn() == null || input.startsOn().getYear() != year
                || input.endsOn().getYear() != year || input.startsOn().isAfter(input.endsOn()))
            throw bad("Las fechas deben estar ordenadas y dentro del ciclo lectivo activo.");
        boolean overlap = periods(tenant,year).stream().anyMatch(p -> p.name().equalsIgnoreCase(name)
                || (!p.endsOn().isBefore(input.startsOn()) && !input.endsOn().isBefore(p.startsOn())));
        if (overlap) throw conflict("Ya existe un período con ese nombre o con fechas superpuestas.");
        var period = new Period(UUID.randomUUID().toString(),name,input.startsOn(),input.endsOn());
        jdbc.update("""
                INSERT INTO gradebook_periods (id,tenant_id,academic_year,name,starts_on,ends_on) VALUES (?,?,?,?,?,?)
                """,period.id(),tenant,year,period.name(),period.startsOn(),period.endsOn());
        return period;
    }

    @GetMapping("/periods/{period}/rooms/{room}/{shift}/subjects/{subject}")
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE','TEACHER')")
    @Transactional(readOnly = true)
    public Sheet sheet(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, @PathVariable String subject, Authentication actor) {
        return sheet(tenant, context(tenant,period,room,shift,subject,actor), scopes.is(actor,"TEACHER"));
    }

    @PostMapping("/periods/{period}/rooms/{room}/{shift}/subjects/{subject}/evaluations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public Evaluation addEvaluation(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, @PathVariable String subject,
            @RequestBody EvaluationInput input, Authentication actor) {
        lock(tenant);
        var context = context(tenant,period,room,shift,subject,actor);
        if (input.date() == null || input.date().isBefore(context.period().startsOn())
                || input.date().isAfter(context.period().endsOn())) throw bad("Elegí una fecha dentro del período.");
        String task = input.taskId();
        String title;
        if (task == null) {
            title = RecordValidation.requiredText(input.title(),"Título",150);
        } else {
            title = jdbc.queryForList("""
                    SELECT title FROM classroom_forum_posts WHERE id=? AND tenant_id=? AND classroom_id=? AND subject_id=?
                      AND academic_year=? AND kind='TASK'
                    """,String.class,task,tenant,room,subject,context.year()).stream().findFirst()
                    .orElseThrow(GradebookController::notFound);
            if (jdbc.queryForObject("SELECT COUNT(*) FROM gradebook_evaluations WHERE source_post_id=? AND shift=?",
                    Integer.class,task,shift) > 0) throw conflict("Esta tarea ya cuenta para un boletín de este turno.");
        }
        var evaluation = new Evaluation(UUID.randomUUID().toString(),title,input.date(),task);
        jdbc.update("""
                INSERT INTO gradebook_evaluations (id,period_id,classroom_id,shift,subject_id,source_post_id,title,assessed_on)
                VALUES (?,?,?,?,?,?,?,?)
                """,evaluation.id(),period,room,shift,subject,task,title,input.date());
        return evaluation;
    }

    @DeleteMapping("/periods/{period}/rooms/{room}/{shift}/subjects/{subject}/evaluations/{evaluation}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public void removeEvaluation(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, @PathVariable String subject,
            @PathVariable String evaluation, Authentication actor) {
        lock(tenant);
        var context = context(tenant,period,room,shift,subject,actor);
        evaluation(context,evaluation);
        jdbc.update("DELETE FROM gradebook_evaluations WHERE id=?",evaluation);
    }

    @PutMapping("/periods/{period}/rooms/{room}/{shift}/subjects/{subject}/evaluations/{evaluation}/notes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public void saveNotes(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, @PathVariable String subject,
            @PathVariable String evaluation, @RequestBody List<NoteInput> notes, Authentication actor) {
        lock(tenant);
        var context = context(tenant,period,room,shift,subject,actor);
        if (evaluation(context,evaluation).taskId() != null)
            throw conflict("Corregí la nota de la tarea desde Espacios de aula.");
        if (notes == null || notes.isEmpty() || notes.size() > context.students().size())
            throw bad("Elegí las notas a guardar.");
        var distinct = new HashSet<String>();
        for (var note : notes) {
            if (note == null || !distinct.add(note.studentId())) throw bad("No se puede repetir un alumno.");
            requireStudent(context.students(),note.studentId());
            var grade = note.grade();
            if (grade != null && (grade.signum() < 0 || grade.compareTo(BigDecimal.TEN) > 0
                    || grade.stripTrailingZeros().scale() > 2))
                throw bad("Ingresá notas de 0 a 10 con hasta dos decimales.");
        }
        for (var note : notes) {
            if (note.grade() == null) {
                jdbc.update("DELETE FROM gradebook_marks WHERE evaluation_id=? AND student_id=?",evaluation,note.studentId());
            } else {
                jdbc.update("""
                        INSERT INTO gradebook_marks (evaluation_id,student_id,grade) VALUES (?,?,?)
                        ON DUPLICATE KEY UPDATE grade=?
                        """,evaluation,note.studentId(),note.grade(),note.grade());
            }
        }
    }

    @PutMapping("/periods/{period}/rooms/{room}/{shift}/subjects/{subject}/remark")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public void saveRemark(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, @PathVariable String subject,
            @RequestBody Remark input, Authentication actor) {
        lock(tenant);
        var context = context(tenant,period,room,shift,subject,actor);
        requireStudent(context.students(),input.studentId());
        String remark = input.remark() == null ? "" : input.remark().strip();
        if (remark.length() > 1000) throw bad("La observación admite hasta 1000 caracteres.");
        if (remark.isEmpty()) {
            jdbc.update("""
                    DELETE FROM gradebook_remarks WHERE period_id=? AND classroom_id=? AND shift=? AND subject_id=? AND student_id=?
                    """,period,room,shift,subject,input.studentId());
        } else {
            jdbc.update("""
                    INSERT INTO gradebook_remarks (period_id,classroom_id,shift,subject_id,student_id,remark) VALUES (?,?,?,?,?,?)
                    ON DUPLICATE KEY UPDATE remark=?
                    """,period,room,shift,subject,input.studentId(),remark,remark);
        }
    }

    @GetMapping("/periods/{period}/rooms/{room}/{shift}/progress")
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE','PRECEPTOR')")
    @Transactional(readOnly = true)
    public List<Progress> progress(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, Authentication actor) {
        return course(tenant,period,room,shift,actor).stream().map(context -> {
            var sheet = sheet(tenant,context,false);
            return new Progress(context.section().subjectName(),sheet.evaluations().size(),
                    sheet.rows().stream().mapToInt(Row::graded).sum(), sheet.evaluations().size() * sheet.rows().size());
        }).toList();
    }

    @GetMapping("/periods/{period}/rooms/{room}/{shift}/drafts")
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    @Transactional(readOnly = true)
    public List<Draft> drafts(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, Authentication actor) {
        return drafts(tenant,course(tenant,period,room,shift,actor));
    }

    @PostMapping("/periods/{period}/rooms/{room}/{shift}/publish")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    @Transactional
    public int publish(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String period,
            @PathVariable String room, @PathVariable String shift, @RequestBody PublishInput input, Authentication actor) {
        lock(tenant);
        var course = course(tenant,period,room,shift,actor);
        var drafts = drafts(tenant,course).stream()
                .filter(d -> input.studentId() == null || input.studentId().equals(d.student().id())).toList();
        if (drafts.isEmpty()) throw notFound();
        if (drafts.stream().anyMatch(d -> d.subjects().stream().noneMatch(s -> s.average() != null)))
            throw bad("Cada boletín a publicar debe incluir al menos una nota.");
        String className = course.getFirst().section().roomName();
        for (Draft draft : drafts) {
            String id = UUID.randomUUID().toString();
            jdbc.update("""
                    INSERT INTO report_cards (id,period_id,student_id,student_name,classroom_name,shift,version,published_by)
                    VALUES (?,?,?,?,?,?,?,?)
                    """,id,period,draft.student().id(),draft.student().name(),className,shift,draft.latestVersion()+1,actor.getName());
            for (var subject : draft.subjects()) {
                jdbc.update("""
                        INSERT INTO report_card_subjects
                        (report_id,subject_id,subject_name,grade,graded_count,pending_count,remark) VALUES (?,?,?,?,?,?,?)
                        """,id,subject.subjectId(),subject.subject(),subject.average(),subject.graded(),subject.pending(),subject.remark());
                for (var assessment : subject.assessments()) {
                    jdbc.update("""
                            INSERT INTO report_card_assessments (report_id,subject_id,evaluation_id,title,assessed_on,grade)
                            VALUES (?,?,?,?,?,?)
                            """,id,subject.subjectId(),assessment.id(),assessment.title(),assessment.date(),assessment.grade());
                }
            }
        }
        return drafts.size();
    }

    @GetMapping("/published")
    @PreAuthorize("hasAnyRole('TUTOR','STUDENT')")
    @Transactional(readOnly = true)
    public List<Report> published(@RequestHeader("X-Institution-Id") String tenant, @RequestParam String studentId,
            Authentication actor) {
        year(tenant);
        requireStudent(linkedStudents(tenant,actor),studentId);
        return jdbc.query("""
                SELECT r.id,p.academic_year,p.name,r.student_name,r.classroom_name,r.shift,r.version,r.published_at
                FROM report_cards r JOIN gradebook_periods p ON p.id=r.period_id
                WHERE p.tenant_id=? AND r.student_id=? AND NOT EXISTS (
                    SELECT 1 FROM report_cards newer WHERE newer.period_id=p.id AND newer.student_id=r.student_id
                    AND newer.version>r.version)
                ORDER BY p.academic_year DESC,p.starts_on DESC
                """,(rs,n) -> new ReportHeader(rs.getString(1),rs.getInt(2),rs.getString(3),rs.getString(4),
                rs.getString(5),rs.getString(6),rs.getInt(7),rs.getTimestamp(8).toInstant()),tenant,studentId)
                .stream().map(header -> new Report(header.id(),header.year(),header.period(),header.student(),header.room(),
                        header.shift(),header.version(),header.publishedAt(),reportSubjects(header.id()))).toList();
    }

    private List<SubjectResult> reportSubjects(String id) {
        var assessments = new HashMap<String,List<AssessmentResult>>();
        jdbc.query("""
                SELECT subject_id,evaluation_id,title,assessed_on,grade FROM report_card_assessments
                WHERE report_id=? ORDER BY assessed_on,title,evaluation_id
                """,rs -> {
            assessments.computeIfAbsent(rs.getString(1),key -> new ArrayList<>()).add(
                    new AssessmentResult(rs.getString(2),rs.getString(3),rs.getObject(4,LocalDate.class),rs.getBigDecimal(5)));
        },id);
        return jdbc.query("""
                SELECT subject_id,subject_name,grade,graded_count,pending_count,remark
                FROM report_card_subjects WHERE report_id=? ORDER BY subject_name,subject_id
                """,(rs,n) -> new SubjectResult(rs.getString(1),rs.getString(2),rs.getBigDecimal(3),
                rs.getInt(4),rs.getInt(5),rs.getString(6),assessments.getOrDefault(rs.getString(1),List.of())),id);
    }

    private List<Draft> drafts(String tenant, List<Context> course) {
        var first = course.getFirst();
        var results = new HashMap<String,List<SubjectResult>>();
        for (var context : course) {
            var sheet = sheet(tenant,context,false);
            for (var row : sheet.rows()) {
                var section = context.section();
                results.computeIfAbsent(row.student().id(),key -> new ArrayList<>()).add(new SubjectResult(
                        section.subjectId(),section.subjectName(),row.average(),row.graded(),row.pending(),row.remark(),
                        sheet.evaluations().stream().map(e -> new AssessmentResult(e.id(),e.title(),e.date(),row.grades().get(e.id())))
                                .toList()));
            }
        }
        var versions = new HashMap<String,Integer>();
        jdbc.query("SELECT student_id,MAX(version) FROM report_cards WHERE period_id=? GROUP BY student_id",
                rs -> { versions.put(rs.getString(1),rs.getInt(2)); },first.period().id());
        return first.students().stream().map(student -> new Draft(student,
                withPreviousGrades(tenant,first,student.id(),results.getOrDefault(student.id(),List.of())),
                versions.getOrDefault(student.id(),0))).toList();
    }

    private List<SubjectResult> withPreviousGrades(String tenant, Context context, String student,
                                                   List<SubjectResult> current) {
        var section = context.section();
        var previous = jdbc.query("""
                SELECT e.subject_id,COALESCE(s.name,'Materia archivada'),e.id,e.title,e.assessed_on,
                       COALESCE(m.grade,d.grade)
                FROM gradebook_evaluations e
                LEFT JOIN academic_subjects s ON s.id=e.subject_id AND s.tenant_id=?
                LEFT JOIN gradebook_marks m ON m.evaluation_id=e.id AND m.student_id=?
                LEFT JOIN classroom_forum_submissions d ON d.post_id=e.source_post_id AND d.student_id=?
                WHERE e.period_id=? AND (e.classroom_id<>? OR e.shift<>?)
                  AND COALESCE(m.grade,d.grade) IS NOT NULL
                  AND (e.source_post_id IS NULL OR NOT EXISTS (
                      SELECT 1 FROM gradebook_evaluations current_eval
                      WHERE current_eval.period_id=e.period_id AND current_eval.classroom_id=?
                        AND current_eval.shift=? AND current_eval.source_post_id=e.source_post_id
                  ))
                ORDER BY e.assessed_on,e.title,e.id
                """,(rs,n) -> new PreviousMark(rs.getString(1),rs.getString(2),new AssessmentResult(
                rs.getString(3),rs.getString(4),rs.getObject(5,LocalDate.class),rs.getBigDecimal(6))),
                tenant,student,student,context.period().id(),section.roomId(),section.shift(),section.roomId(),section.shift());
        if (previous.isEmpty()) return current;
        var merged = new java.util.LinkedHashMap<String,SubjectResult>();
        current.forEach(subject -> merged.put(subject.subjectId(),subject));
        for (var group : previous.stream().collect(java.util.stream.Collectors.groupingBy(PreviousMark::subjectId)).values()) {
            var first = group.getFirst();
            SubjectResult present = merged.get(first.subjectId());
            var assessments = new ArrayList<AssessmentResult>();
            if (present != null) assessments.addAll(present.assessments());
            group.forEach(mark -> assessments.add(mark.assessment()));
            var grades = assessments.stream().map(AssessmentResult::grade).filter(java.util.Objects::nonNull).toList();
            BigDecimal average = grades.stream().reduce(BigDecimal.ZERO,BigDecimal::add)
                    .divide(BigDecimal.valueOf(grades.size()),2,RoundingMode.HALF_UP);
            merged.put(first.subjectId(),new SubjectResult(first.subjectId(),first.subject(),average,grades.size(),
                    assessments.size()-grades.size(),present == null ? "" : present.remark(),List.copyOf(assessments)));
        }
        return merged.values().stream().sorted(java.util.Comparator.comparing(SubjectResult::subject)
                .thenComparing(SubjectResult::subjectId)).toList();
    }

    private Sheet sheet(String tenant, Context context, boolean withTasks) {
        var section = context.section();
        String period = context.period().id();
        String room = section.roomId();
        String shift = section.shift();
        String subject = section.subjectId();
        var evaluations = evaluations(context);
        var grades = new HashMap<String,Map<String,BigDecimal>>();
        jdbc.query("""
                SELECT e.id,m.student_id,m.grade
                FROM gradebook_evaluations e JOIN gradebook_marks m ON m.evaluation_id=e.id
                WHERE e.period_id=? AND e.classroom_id=? AND e.shift=? AND e.subject_id=? AND e.source_post_id IS NULL
                UNION ALL
                SELECT e.id,d.student_id,d.grade
                FROM gradebook_evaluations e JOIN classroom_forum_submissions d ON d.post_id=e.source_post_id
                WHERE e.period_id=? AND e.classroom_id=? AND e.shift=? AND e.subject_id=? AND d.grade IS NOT NULL
                """, rs -> { grades.computeIfAbsent(rs.getString(2), key -> new HashMap<>()).put(rs.getString(1),rs.getBigDecimal(3)); },
                period,room,shift,subject,period,room,shift,subject);
        var remarks = new HashMap<String,String>();
        jdbc.query("""
                SELECT student_id,remark FROM gradebook_remarks WHERE period_id=? AND classroom_id=? AND shift=? AND subject_id=?
                """, rs -> { remarks.put(rs.getString(1),rs.getString(2)); },period,room,shift,subject);
        var rows = context.students().stream().map(student -> {
            var marks = grades.getOrDefault(student.id(),Map.of());
            BigDecimal average = marks.isEmpty() ? null : marks.values().stream().reduce(BigDecimal.ZERO,BigDecimal::add)
                    .divide(BigDecimal.valueOf(marks.size()),2,RoundingMode.HALF_UP);
            return new Row(student,marks,remarks.getOrDefault(student.id(),""),average,marks.size(),evaluations.size()-marks.size());
        }).toList();
        List<Task> tasks = withTasks ? jdbc.query("""
                SELECT p.id,p.title,p.due_date FROM classroom_forum_posts p
                WHERE p.tenant_id=? AND p.classroom_id=? AND p.subject_id=? AND p.academic_year=? AND p.kind='TASK'
                  AND NOT EXISTS (SELECT 1 FROM gradebook_evaluations e WHERE e.source_post_id=p.id AND e.shift=?)
                ORDER BY p.created_at DESC,p.id
                """,(rs,n) -> new Task(rs.getString(1),rs.getString(2),rs.getObject(3,LocalDate.class)),
                tenant,room,subject,context.year(),shift) : List.of();
        return new Sheet(evaluations,tasks,rows);
    }

    private Evaluation evaluation(Context context, String id) {
        return evaluations(context).stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow(GradebookController::notFound);
    }

    private List<Evaluation> evaluations(Context context) {
        var section = context.section();
        return jdbc.query("""
                SELECT id,title,assessed_on,source_post_id FROM gradebook_evaluations
                WHERE period_id=? AND classroom_id=? AND shift=? AND subject_id=? ORDER BY assessed_on,title,id
                """,(rs,n) -> new Evaluation(rs.getString(1),rs.getString(2),rs.getObject(3,LocalDate.class),rs.getString(4)),
                context.period().id(),section.roomId(),section.shift(),section.subjectId());
    }

    private Context context(String tenant, String period, String room, String shift, String subject, Authentication actor) {
        return course(tenant,period,room,shift,actor).stream().filter(c -> c.section().subjectId().equals(subject))
                .findFirst().orElseThrow(GradebookController::notFound);
    }

    private List<Context> course(String tenant, String id, String room, String shift, Authentication actor) {
        int year = year(tenant);
        Period period = periods(tenant,year).stream().filter(p -> p.id().equals(id)).findFirst()
                .orElseThrow(GradebookController::notFound);
        var sections = sections(tenant,actor).stream().filter(s -> s.roomId().equals(room) && s.shift().equals(shift)).toList();
        if (sections.isEmpty()) throw notFound();
        var roster = jdbc.query("""
                SELECT id,CONCAT(last_name,', ',first_name) FROM students WHERE tenant_id=? AND academic_year=?
                  AND classroom=? AND student_shift=? AND status='ACTIVE' ORDER BY last_name,first_name,id
                """,(rs,n) -> new Person(rs.getString(1),rs.getString(2)),tenant,year,sections.getFirst().roomName(),shift);
        return sections.stream().map(section -> new Context(year,period,section,roster)).toList();
    }

    private List<Section> sections(String tenant, Authentication actor) {
        boolean teacher = scopes.is(actor,"TEACHER");
        String sql = """
                SELECT DISTINCT r.id,r.name,sh.shift,s.id,s.name
                FROM staff_assignments a
                JOIN institution_staff t ON t.id=a.staff_id AND t.tenant_id=a.tenant_id
                JOIN institution_classrooms_config r ON r.tenant_id=a.tenant_id AND r.name=a.classroom
                JOIN (SELECT 'MANANA' AS shift UNION ALL SELECT 'TARDE') sh
                   ON r.shift IN (sh.shift,'AMBOS') AND a.shift IN (sh.shift,'AMBOS')
                JOIN academic_subjects s ON s.tenant_id=a.tenant_id AND s.name=a.subject
                WHERE a.tenant_id=? AND t.role='TEACHER' AND t.status='ACTIVE'
                """;
        if (teacher) sql += " AND t.id=?";
        return jdbc.query(sql+" ORDER BY r.name,r.id,sh.shift,s.name,s.id",(rs,n) ->
                new Section(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5)),
                teacher ? new Object[]{tenant,scopes.teacherStaffId(actor,tenant)} : new Object[]{tenant});
    }

    private List<Period> periods(String tenant, int year) {
        return jdbc.query("""
                SELECT id,name,starts_on,ends_on FROM gradebook_periods
                WHERE tenant_id=? AND academic_year=? ORDER BY starts_on,id
                """,(rs,n) -> new Period(rs.getString(1),rs.getString(2),rs.getObject(3,LocalDate.class),
                rs.getObject(4,LocalDate.class)),tenant,year);
    }

    private List<Person> linkedStudents(String tenant, Authentication actor) {
        var linked = scopes.is(actor,"STUDENT") ? students.findById(scopes.verifiedStudentId(actor,tenant)).stream().toList()
                : students.findByTenantIdAndTutor(tenant,scopes.verifiedTutorId(actor,tenant));
        return linked.stream().filter(s -> tenant.equals(s.getTenantId()))
                .map(s -> new Person(s.getId(),s.getFirstName()+" "+s.getLastName())).toList();
    }

    private int year(String tenant) {
        return jdbc.query("""
                SELECT p.academic_year FROM tenants t LEFT JOIN school_profiles p ON p.tenant_id=t.id
                WHERE t.id=? AND t.education_level IN ('PRIMARIA','SECUNDARIA')
                """,(rs,n) -> rs.getObject(1,Integer.class),tenant).stream()
                .map(y -> y == null ? LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires")).getYear() : y)
                .findFirst().orElseThrow(GradebookController::notFound);
    }

    private void lock(String tenant) {
        if (jdbc.queryForList("SELECT id FROM tenants WHERE id=? FOR UPDATE",String.class,tenant).isEmpty())
            throw notFound();
    }

    private static Person requireStudent(List<Person> people, String id) {
        return people.stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow(GradebookController::notFound);
    }

    private boolean family(Authentication actor) { return scopes.is(actor,"TUTOR") || scopes.is(actor,"STUDENT"); }
    private static ResponseStatusException notFound() { return new ResponseStatusException(HttpStatus.NOT_FOUND,"Notas o boletín no disponibles."); }
    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT,message); }
}
