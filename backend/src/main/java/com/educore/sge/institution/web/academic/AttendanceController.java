package com.educore.sge.institution.web.academic;

import com.educore.sge.auth.RoleScopeService;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/attendance")
@PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE','PRECEPTOR','TEACHER','TUTOR','STUDENT')")
public class AttendanceController {
    private static final ZoneId SCHOOL_ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private final JdbcTemplate jdbc;
    private final RoleScopeService scopes;

    public AttendanceController(JdbcTemplate jdbc, RoleScopeService scopes) {
        this.jdbc = jdbc;
        this.scopes = scopes;
    }

    public record Room(String id, String name, String shift) {}
    public record Policy(Integer limitUnits, boolean countExcused) {}
    public record Overview(int year, List<Room> rooms, Policy policy) {}
    public record Person(String id, String name) {}
    public record Mark(String studentId, Integer units, boolean excused) {}
    public record Day(int revision, List<Person> students, List<Mark> marks) {}
    public record SaveDay(int revision, List<Mark> marks) {}
    public record DatedMark(LocalDate date, int units, boolean excused) {}
    public record Month(List<LocalDate> savedDates, List<LocalDate> closedDates, List<Person> students,
                        List<DatedMark> marks, Map<String, Integer> totals, int totalUnits, int excusedUnits, Policy policy) {}
    private record DayKey(String id, int revision) {}

    @GetMapping
    @Transactional(readOnly = true)
    public Overview overview(@RequestHeader("X-Institution-Id") String tenant, Authentication actor) {
        int year = year(tenant);
        return new Overview(year, rooms(tenant, year, actor), policy(tenant, year));
    }

    @GetMapping("/month")
    @Transactional(readOnly = true)
    public Month month(@RequestHeader("X-Institution-Id") String tenant, @RequestParam String roomId,
            @RequestParam String shift, @RequestParam LocalDate month,
            @RequestParam(required = false) String studentId, Authentication actor) {
        int year = year(tenant);
        if (year != month.getYear()) throw bad("Elegí un mes del ciclo lectivo activo.");
        Room room = requireRoom(tenant, year, roomId, shift, actor);
        LocalDate start = YearMonth.from(month).atDay(1);
        LocalDate end = start.plusMonths(1);
        List<Person> students = roster(tenant, year, room, shift, actor);
        var saved = jdbc.query("""
                SELECT class_date FROM attendance_days WHERE tenant_id=? AND classroom_id=? AND shift=?
                  AND academic_year=? AND class_date>=? AND class_date<?
                """, (rs, n) -> rs.getObject(1, LocalDate.class), tenant, roomId, shift, year, start, end);
        var closed = jdbc.query("""
                SELECT DISTINCT date FROM school_calendar_events WHERE tenant_id=? AND date>=? AND date<?
                  AND section='GENERAL' AND category IN ('FERIADO','SIN_CLASES')
                """, (rs, n) -> rs.getObject(1, LocalDate.class), tenant, start, end);
        Policy policy = policy(tenant, year);
        if (studentId == null) {
            var allowed = students.stream().map(Person::id).collect(java.util.stream.Collectors.toSet());
            var totals = new HashMap<String, Integer>();
            jdbc.query("""
                    SELECT m.student_id,SUM(m.units) FROM attendance_days d JOIN attendance_marks m ON m.day_id=d.id
                    WHERE d.tenant_id=? AND d.academic_year=? AND (? OR NOT m.excused)
                    GROUP BY m.student_id
                    """, rs -> {
                if (allowed.contains(rs.getString(1))) totals.put(rs.getString(1), rs.getInt(2));
            }, tenant, year, policy.countExcused());
            return new Month(saved, closed, students, List.of(), totals, 0, 0, policy);
        }
        if (students.stream().noneMatch(s -> s.id().equals(studentId))) throw unavailable();
        // Totales por alumno y ciclo. Incluye ausencias previas a un cambio de aula.
        var marks = jdbc.query("""
                SELECT d.class_date, m.units, m.excused FROM attendance_days d
                JOIN attendance_marks m ON m.day_id=d.id
                WHERE d.tenant_id=? AND d.academic_year=? AND m.student_id=?
                ORDER BY d.class_date
                """, (rs, n) -> new DatedMark(rs.getObject(1, LocalDate.class), rs.getInt(2), rs.getBoolean(3)),
                tenant, year, studentId);
        int excused = marks.stream().filter(DatedMark::excused).mapToInt(DatedMark::units).sum();
        int total = marks.stream().filter(m -> policy.countExcused() || !m.excused()).mapToInt(DatedMark::units).sum();
        return new Month(saved, closed, students, marks.stream().filter(m -> !m.date().isBefore(start)
                && m.date().isBefore(end)).toList(), Map.of(), total, excused, policy);
    }

    @GetMapping("/day")
    @PreAuthorize("hasAnyRole('DIRECTOR','PRECEPTOR')")
    @Transactional(readOnly = true)
    public Day day(@RequestHeader("X-Institution-Id") String tenant, @RequestParam String roomId,
                   @RequestParam String shift, @RequestParam LocalDate date, Authentication actor) {
        int year = year(tenant);
        if (date.getYear() != year) throw bad("Elegí una fecha del ciclo lectivo activo.");
        Room room = requireRoom(tenant, year, roomId, shift, actor);
        return day(tenant, room, shift, date, roster(tenant, year, room, shift, actor));
    }

    @PutMapping("/day")
    @PreAuthorize("hasAnyRole('DIRECTOR','PRECEPTOR')")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Day save(@RequestHeader("X-Institution-Id") String tenant, @RequestParam String roomId,
            @RequestParam String shift, @RequestParam LocalDate date, @RequestBody SaveDay request, Authentication actor) {
        int year = year(tenant);
        if (date.getYear() != year || date.isAfter(LocalDate.now(SCHOOL_ZONE)) || date.getDayOfWeek().getValue() > 5)
            throw bad("Elegí un día de clase del ciclo activo, hasta hoy.");
        Room room = requireRoom(tenant, year, roomId, shift, actor);
        jdbc.queryForObject("SELECT id FROM tenants WHERE id=? FOR UPDATE", String.class, tenant);
        if (jdbc.queryForObject("""
                SELECT COUNT(*) FROM school_calendar_events WHERE tenant_id=? AND date=?
                AND section='GENERAL' AND category IN ('FERIADO','SIN_CLASES')
                """, Integer.class, tenant, date) > 0) throw bad("La fecha está marcada sin clases.");
        var current = day(tenant, room, shift, date, roster(tenant, year, room, shift, actor));
        if (current.revision() != request.revision())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Otra persona guardó la lista. Volvé a abrir el día.");
        var allowed = current.students().stream().map(Person::id).collect(java.util.stream.Collectors.toSet());
        var proposed = new HashMap<String, Mark>();
        if (request.marks() == null || request.marks().isEmpty() || request.marks().size() != allowed.size())
            throw bad("Completá la asistencia de todos los alumnos.");
        for (Mark mark : request.marks()) {
            if (mark == null || !allowed.contains(mark.studentId()) || mark.units() == null || mark.units() < 0
                    || mark.units() > 2 || (mark.units() == 0 && mark.excused()) || proposed.put(mark.studentId(), mark) != null)
                throw bad("Revisá los alumnos y el tipo de falta.");
        }
        var recordedElsewhere = jdbc.queryForList("""
                SELECT m.student_id FROM attendance_days d JOIN attendance_marks m ON m.day_id=d.id
                WHERE d.tenant_id=? AND d.class_date=? AND d.shift=? AND d.classroom_id<>?
                """, String.class, tenant, date, shift, roomId);
        if (recordedElsewhere.stream().anyMatch(proposed::containsKey))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hay alumnos ya registrados ese día y turno en otro curso.");
        DayKey key = dayKey(tenant, roomId, shift, date);
        var old = current.marks().stream().collect(java.util.stream.Collectors.toMap(Mark::studentId, m -> m));
        var changes = proposed.values().stream().filter(m -> !m.equals(old.get(m.studentId()))).toList();
        if (changes.isEmpty()) return current;
        int revision = current.revision() + 1;
        String id = key == null ? UUID.randomUUID().toString() : key.id();
        if (key == null) {
            jdbc.update("""
                    INSERT INTO attendance_days (id,tenant_id,classroom_id,academic_year,shift,class_date,revision)
                    VALUES (?,?,?,?,?,?,?)
                    """, id, tenant, roomId, year, shift, date, revision);
        } else {
            jdbc.update("UPDATE attendance_days SET revision=? WHERE id=?", revision, id);
        }
        for (var mark : changes) {
            Mark previous = old.get(mark.studentId());
            jdbc.update("""
                    INSERT INTO attendance_marks (day_id,student_id,units,excused) VALUES (?,?,?,?)
                    ON DUPLICATE KEY UPDATE units=?, excused=?
                    """, id, mark.studentId(), mark.units(), mark.excused(), mark.units(), mark.excused());
            jdbc.update("""
                    INSERT INTO attendance_changes (day_id,revision,student_id,old_units,old_excused,units,excused,actor_email)
                    VALUES (?,?,?,?,?,?,?,?)
                    """, id, revision, mark.studentId(), previous == null ? null : previous.units(),
                    previous == null ? null : previous.excused(), mark.units(), mark.excused(), actor.getName());
        }
        return day(tenant, room, shift, date, current.students());
    }

    @PutMapping("/policy")
    @PreAuthorize("hasRole('DIRECTOR')")
    @Transactional
    public Policy setPolicy(@RequestHeader("X-Institution-Id") String tenant, @RequestBody Policy input) {
        int year = year(tenant);
        Integer limit = input.limitUnits();
        if (limit != null && (limit < 1 || limit > 730)) throw bad("Ingresá un límite válido en medias faltas.");
        jdbc.update("""
                INSERT INTO attendance_policies (tenant_id,academic_year,limit_units,count_excused) VALUES (?,?,?,?)
                ON DUPLICATE KEY UPDATE limit_units=?, count_excused=?
                """, tenant, year, limit, input.countExcused(), limit, input.countExcused());
        return input;
    }

    private Day day(String tenant, Room room, String shift, LocalDate date, List<Person> current) {
        DayKey key = dayKey(tenant, room.id(), shift, date);
        if (key == null) return new Day(0, current, List.of());
        var marks = jdbc.query("SELECT student_id,units,excused FROM attendance_marks WHERE day_id=?",
                (rs,n) -> new Mark(rs.getString(1), rs.getInt(2), rs.getBoolean(3)), key.id());
        var previous = jdbc.query("""
                SELECT s.id,CONCAT(s.first_name,' ',s.last_name) FROM students s
                JOIN attendance_marks m ON m.student_id=s.id WHERE m.day_id=? AND s.tenant_id=?
                """, (rs,n) -> new Person(rs.getString(1), rs.getString(2)), key.id(), tenant);
        var people = new java.util.LinkedHashMap<String, Person>();
        current.forEach(p -> people.put(p.id(), p));
        previous.forEach(p -> people.putIfAbsent(p.id(), p));
        var visible = marks.stream().filter(m -> people.containsKey(m.studentId())).toList();
        return new Day(key.revision(), List.copyOf(people.values()), visible);
    }

    private DayKey dayKey(String tenant, String room, String shift, LocalDate date) {
        return jdbc.query("""
                SELECT id,revision FROM attendance_days WHERE tenant_id=? AND classroom_id=? AND shift=? AND class_date=?
                """, (rs,n) -> new DayKey(rs.getString(1), rs.getInt(2)), tenant, room, shift, date)
                .stream().findFirst().orElse(null);
    }

    private Policy policy(String tenant, int year) {
        return jdbc.query("SELECT limit_units,count_excused FROM attendance_policies WHERE tenant_id=? AND academic_year=?",
                (rs,n) -> new Policy(rs.getObject(1, Integer.class), rs.getBoolean(2)), tenant, year)
                .stream().findFirst().orElse(new Policy(null, true));
    }

    private int year(String tenant) {
        return jdbc.query("""
                SELECT p.academic_year FROM tenants t LEFT JOIN school_profiles p ON p.tenant_id=t.id
                WHERE t.id=? AND t.education_level IN ('PRIMARIA','SECUNDARIA')
                """, (rs,n) -> rs.getObject(1, Integer.class), tenant).stream()
                .map(y -> y == null ? LocalDate.now(SCHOOL_ZONE).getYear() : y).findFirst().orElseThrow(AttendanceController::unavailable);
    }

    private List<Room> rooms(String tenant, int year, Authentication actor) {
        var available = jdbc.query("""
                SELECT id,name,shift FROM institution_classrooms_config WHERE tenant_id=? ORDER BY name,shift
                """, (rs,n) -> new Room(rs.getString(1), rs.getString(2), rs.getString(3)), tenant);
        if (scopes.is(actor,"TEACHER")) {
            var assigned = scopes.teacherClassrooms(actor, tenant);
            return available.stream().filter(r -> assigned.contains(r.name())).toList();
        }
        if (scopes.is(actor,"TUTOR") || scopes.is(actor,"STUDENT"))
            return available.stream().filter(r -> !roster(tenant, year, r, r.shift(), actor).isEmpty()).toList();
        return available;
    }

    private Room requireRoom(String tenant, int year, String roomId, String shift, Authentication actor) {
        if (!List.of("MANANA", "TARDE").contains(shift)) throw bad("Seleccioná un turno.");
        return rooms(tenant, year, actor).stream().filter(r -> r.id().equals(roomId)
                        && (r.shift().equals(shift) || r.shift().equals("AMBOS")))
                .filter(r -> !scopes.is(actor,"TEACHER") || teacherAssigned(tenant, r, shift, actor))
                .filter(r -> !(scopes.is(actor,"TUTOR") || scopes.is(actor,"STUDENT"))
                        || !roster(tenant, year, r, shift, actor).isEmpty()).findFirst()
                .orElseThrow(AttendanceController::unavailable);
    }

    private boolean teacherAssigned(String tenant, Room room, String shift, Authentication actor) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM staff_assignments a WHERE a.tenant_id=? AND a.staff_id=?
                  AND a.classroom=? AND a.shift IN (?, 'AMBOS')
                """, Integer.class, tenant, scopes.teacherStaffId(actor,tenant), room.name(), shift) > 0;
    }

    private List<Person> roster(String tenant, int year, Room room, String shift, Authentication actor) {
        var params = new java.util.ArrayList<>(List.<Object>of(tenant, year, room.name(), shift, shift));
        String sql = """
                SELECT s.id, CONCAT(s.first_name,' ',s.last_name) FROM students s
                WHERE s.tenant_id=? AND s.academic_year=? AND s.classroom=? AND s.status='ACTIVE'
                  AND (s.student_shift=? OR ?='AMBOS')
                """;
        if (scopes.is(actor,"STUDENT")) {
            sql += " AND s.id=?";
            params.add(scopes.verifiedStudentId(actor, tenant));
        } else if (scopes.is(actor,"TUTOR")) {
            sql += " AND EXISTS (SELECT 1 FROM student_tutors st WHERE st.student_id=s.id AND st.tutor_id=?)";
            params.add(scopes.verifiedTutorId(actor, tenant));
        }
        return jdbc.query(sql + " ORDER BY s.last_name,s.first_name,s.id",
                (rs,n) -> new Person(rs.getString(1), rs.getString(2)), params.toArray());
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Asistencia no disponible para este curso.");
    }
}
