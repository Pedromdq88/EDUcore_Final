
package com.educore.sge.institution.web.academic;

import com.educore.sge.institution.infrastructure.entity.ClassScheduleJpaEntity;
import com.educore.sge.institution.infrastructure.repository.ClassScheduleRepository;
import com.educore.sge.institution.infrastructure.repository.ClassroomConfigRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.UUID;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;

    @RestController
    @RequestMapping("/api/v1/class-schedules")
    public class ClassScheduleController {
        private final ClassScheduleRepository schedules;
        private final ClassroomConfigRepository classrooms;
        private final com.educore.sge.auth.RoleScopeService scopes;
        private final com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository students;
        private final JdbcTemplate jdbc;
        public ClassScheduleController(ClassScheduleRepository schedules, ClassroomConfigRepository classrooms, com.educore.sge.auth.RoleScopeService scopes, com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository students, JdbcTemplate jdbc) {
            this.schedules = schedules;
            this.classrooms = classrooms;
            this.scopes=scopes;
            this.students = students;
            this.jdbc = jdbc;
        }
        @GetMapping
        public List<ClassScheduleJpaEntity> list(@RequestHeader("X-Institution-Id") String tenant,
            org.springframework.security.core.Authentication authentication) {
            var entries=schedules.findByTenantId(tenant);
            if(scopes.is(authentication,"TEACHER")){
                String staffId = scopes.teacherStaffId(authentication,tenant);
                var assigned = new java.util.HashSet<>(jdbc.queryForList("""
                        SELECT DISTINCT CONCAT(r.id,'/',sub.id) FROM institution_classrooms_config r
                        JOIN staff_assignments a ON a.tenant_id=r.tenant_id AND a.classroom=r.name
                          AND (r.shift='AMBOS' OR r.shift=a.shift)
                        JOIN academic_subjects sub ON sub.tenant_id=a.tenant_id AND sub.name=a.subject
                        WHERE r.tenant_id=? AND a.staff_id=?
                        """,String.class,tenant,staffId));
                return entries.stream().filter(e -> staffId.equals(e.getTeacherId())
                        && assigned.contains(e.getClassroomId()+"/"+e.getSubjectId())).toList();
            }
            if (scopes.is(authentication, "TUTOR") || scopes.is(authentication, "STUDENT")) {
                var linked = scopes.is(authentication,"STUDENT")
                        ? students.findById(scopes.verifiedStudentId(authentication, tenant)).stream().toList()
                        : students.findByTenantIdAndTutor(tenant, scopes.verifiedTutorId(authentication, tenant));
                var ids = classrooms.findByTenantId(tenant).stream()
                    .filter(room -> scopes.tutorCanReadClassroom(room, linked.stream().filter(s -> s.getStatus() == com.educore.sge.kindergarten.infrastructure.entity.StudentStatus.ACTIVE).toList()))
                    .map(room -> room.getId()).collect(java.util.stream.Collectors.toSet());
                return entries.stream().filter(entry -> ids.contains(entry.getClassroomId())).toList();
            }
            return entries;
        }
        @PostMapping
        @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
        @Transactional
        public ClassScheduleJpaEntity create(@RequestHeader("X-Institution-Id") String tenant,
                                             @RequestBody ClassScheduleJpaEntity item) {
            lockTenant(tenant);
            var today = today();
            Integer year = jdbc.query("""
                    SELECT academic_year FROM school_profiles WHERE tenant_id=?
                    """, (rs,n) -> rs.getInt(1),tenant).stream().findFirst().orElse(today.getYear());
            var start = LocalDate.of(year,1,1);
            var end = start.plusYears(1);
            if (!today.isBefore(end))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Elegí un ciclo lectivo vigente para programar clases.");
            item.setValidFrom(today.isAfter(start) ? today : start);
            item.setValidUntil(end);
            validate(tenant, item, null);
            item.setId(UUID.randomUUID().toString());
            item.setTenantId(tenant);
            return schedules.save(item);
        }
        @PutMapping("/{id}")
        @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
        @Transactional
        public ClassScheduleJpaEntity update(@RequestHeader("X-Institution-Id") String tenant,
                                             @PathVariable String id, @RequestBody ClassScheduleJpaEntity item) {
            lockTenant(tenant);
            ClassScheduleJpaEntity old = owned(tenant, id);
            LocalDate today = today();
            if (!today.isBefore(old.getValidUntil()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El horario ya finalizó.");
            LocalDate effective = today.isAfter(old.getValidFrom()) ? today : old.getValidFrom();
            item.setValidFrom(effective);
            item.setValidUntil(old.getValidUntil());
            validate(tenant, item, id);
            boolean newClass = !Objects.equals(old.getDayOfWeek(),item.getDayOfWeek())
                    || !Objects.equals(old.getClassroomId(),item.getClassroomId())
                    || !Objects.equals(old.getTeacherId(),item.getTeacherId())
                    || !Objects.equals(old.getSubjectId(),item.getSubjectId());
            if (newClass && jdbc.queryForObject("""
                    SELECT COUNT(*) FROM class_schedule_exceptions WHERE schedule_id=? AND class_date>=? AND class_date<?
                    """,Integer.class,id,effective,old.getValidUntil()) > 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Quitá los cambios puntuales futuros antes de cambiar la clase semanal.");
            item.setTenantId(tenant);
            if (!effective.isAfter(old.getValidFrom())) {
                item.setId(id);
                return schedules.save(item);
            }
            old.setValidUntil(effective);
            item.setId(UUID.randomUUID().toString());
            var saved = schedules.saveAndFlush(item);
            jdbc.update("""
                    UPDATE class_schedule_exceptions SET schedule_id=? WHERE schedule_id=? AND class_date>=? AND class_date<?
                    """,saved.getId(),id,effective,saved.getValidUntil());
            return saved;
        }
        @DeleteMapping("/{id}")
        @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
        @Transactional
        public void delete(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String id) {
            lockTenant(tenant);
            var item = owned(tenant,id);
            LocalDate end = today();
            if (!end.isBefore(item.getValidUntil())) return;
            if (!end.isAfter(item.getValidFrom())) schedules.delete(item);
            else item.setValidUntil(end);
        }
        public record LessonOption(String subjectId, String subject, String teacherId, String teacherName) {}
        public record LessonException(String scheduleId, LocalDate date, LocalTime startTime, LocalTime endTime) {}
        public record ExceptionInput(LocalTime startTime, LocalTime endTime) {}

        @GetMapping("/options")
        @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
        public List<LessonOption> options(@RequestHeader("X-Institution-Id") String tenant, @RequestParam String classroomId) {
            return jdbc.query("""
                    SELECT DISTINCT sub.id,sub.name,t.id,CONCAT(t.first_name,' ',t.last_name)
                    FROM institution_classrooms_config r
                    JOIN staff_assignments a ON a.tenant_id=r.tenant_id AND a.classroom=r.name
                       AND (r.shift='AMBOS' OR r.shift=a.shift)
                    JOIN academic_subjects sub ON sub.tenant_id=a.tenant_id AND sub.name=a.subject
                    JOIN institution_staff t ON t.id=a.staff_id AND t.tenant_id=a.tenant_id
                    WHERE r.tenant_id=? AND r.id=? AND t.status='ACTIVE' AND t.role='TEACHER'
                    ORDER BY sub.name, 4, t.id
                    """, (rs,n) -> new LessonOption(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4)),
                    tenant, classroomId);
        }

        @GetMapping("/exceptions")
        public List<LessonException> exceptions(@RequestHeader("X-Institution-Id") String tenant, Authentication actor) {
            var allowed = list(tenant, actor).stream().map(ClassScheduleJpaEntity::getId).collect(java.util.stream.Collectors.toSet());
            return jdbc.query("""
                    SELECT e.schedule_id,e.class_date,e.start_time,e.end_time FROM class_schedule_exceptions e
                    JOIN class_schedules s ON s.id=e.schedule_id WHERE s.tenant_id=?
                    """, (rs,n) -> new LessonException(rs.getString(1),rs.getObject(2,LocalDate.class),
                    rs.getObject(3,LocalTime.class),rs.getObject(4,LocalTime.class)), tenant).stream()
                    .filter(e -> allowed.contains(e.scheduleId())).toList();
        }

        @PutMapping("/{id}/exceptions/{date}")
        @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
        @Transactional
        public void changeOneClass(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String id,
                @PathVariable LocalDate date, @RequestBody ExceptionInput input) {
            lockTenant(tenant);
            var item = owned(tenant,id);
            if (date.isBefore(today()) || !applies(item,date) || date.getDayOfWeek().getValue() != item.getDayOfWeek()
                    || ((input.startTime() == null) != (input.endTime() == null))
                    || (input.startTime() != null && !input.startTime().isBefore(input.endTime())))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Revisá el día y la franja horaria.");
            if (input.startTime() != null) {
                var overrides = jdbc.query("""
                        SELECT e.schedule_id,e.class_date,e.start_time,e.end_time FROM class_schedule_exceptions e
                        JOIN class_schedules s ON s.id=e.schedule_id WHERE s.tenant_id=? AND e.class_date=?
                        """,(rs,n) -> new LessonException(rs.getString(1),rs.getObject(2,LocalDate.class),
                        rs.getObject(3,LocalTime.class),rs.getObject(4,LocalTime.class)),tenant,date).stream()
                        .collect(java.util.stream.Collectors.toMap(LessonException::scheduleId,e -> e));
                for (var other : schedules.findByTenantId(tenant)) {
                    if (other.getId().equals(id) || !applies(other,date) || !other.getDayOfWeek().equals(item.getDayOfWeek()) || !sharesResource(item,other))
                        continue;
                    var override = overrides.get(other.getId());
                    var start = override == null ? other.getStartTime() : override.startTime();
                    var end = override == null ? other.getEndTime() : override.endTime();
                    if (start != null && input.startTime().isBefore(end) && start.isBefore(input.endTime()))
                        throw new ResponseStatusException(HttpStatus.CONFLICT,"La nueva franja se superpone con otra clase.");
                }
            }
            jdbc.update("""
                    INSERT INTO class_schedule_exceptions (schedule_id,class_date,start_time,end_time) VALUES (?,?,?,?)
                    ON DUPLICATE KEY UPDATE start_time=?,end_time=?
                    """,id,date,input.startTime(),input.endTime(),input.startTime(),input.endTime());
        }

        @DeleteMapping("/{id}/exceptions/{date}")
        @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
        @Transactional
        public void restoreClass(@RequestHeader("X-Institution-Id") String tenant, @PathVariable String id, @PathVariable LocalDate date) {
            lockTenant(tenant);
            var item = owned(tenant,id);
            changeOneClass(tenant,id,date,new ExceptionInput(item.getStartTime(),item.getEndTime()));
            jdbc.update("DELETE FROM class_schedule_exceptions WHERE schedule_id=? AND class_date=?",id,date);
        }

        private void lockTenant(String tenant) {
            jdbc.queryForObject("SELECT id FROM tenants WHERE id=? FOR UPDATE", String.class, tenant);
        }

        private static boolean sharesResource(ClassScheduleJpaEntity one, ClassScheduleJpaEntity other) {
            if (one.getClassroomId().equals(other.getClassroomId())) return true;
            if (one.getTeacherId() != null && other.getTeacherId() != null) return one.getTeacherId().equals(other.getTeacherId());
            return one.getTeacherName().trim().equalsIgnoreCase(other.getTeacherName().trim());
        }
        private ClassScheduleJpaEntity owned(String tenant, String id) {
            ClassScheduleJpaEntity item = schedules.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Horario no encontrado"));
            if (!tenant.equals(item.getTenantId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Horario de otra institución");
            return item;
        }
        private void validate(String tenant, ClassScheduleJpaEntity item, String ignoreId) {
            if (item.getClassroomId() != null && item.getSubjectId() != null && item.getTeacherId() != null) {
                var option = options(tenant,item.getClassroomId()).stream()
                        .filter(o -> o.subjectId().equals(item.getSubjectId()) && o.teacherId().equals(item.getTeacherId()))
                        .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,"La materia y el docente deben estar asignados al aula."));
                item.setSubject(option.subject());
                item.setTeacherName(option.teacherName());
            } else {

                boolean legacy = ignoreId != null && schedules.findById(ignoreId).filter(old -> old.getSubjectId() == null
                        && java.util.Objects.equals(old.getClassroomId(),item.getClassroomId())
                        && java.util.Objects.equals(old.getSubject(),item.getSubject())
                        && java.util.Objects.equals(old.getTeacherName(),item.getTeacherName())).isPresent();
                if (!legacy)
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Seleccioná una asignación del aula.");
                item.setSubjectId(null);
                item.setTeacherId(null);
            }
            if (item.getClassroomId() == null || item.getSubject() == null || item.getSubject().isBlank()
                    || item.getTeacherName() == null || item.getTeacherName().isBlank()
                    || item.getDayOfWeek() == null || item.getDayOfWeek() < 1 || item.getDayOfWeek() > 7
                    || item.getStartTime() == null || item.getEndTime() == null
                    || !item.getStartTime().isBefore(item.getEndTime()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de horario inválidos");
            var classroom = classrooms.findById(item.getClassroomId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Aula inexistente"));
            if (!tenant.equals(classroom.getTenantId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Aula de otra institución");
            var changes = jdbc.query("""
                    SELECT e.schedule_id,e.class_date,e.start_time,e.end_time FROM class_schedule_exceptions e
                    JOIN class_schedules s ON s.id=e.schedule_id WHERE s.tenant_id=? AND s.day_of_week=?
                    """,(rs,n) -> new LessonException(rs.getString(1),rs.getObject(2,LocalDate.class),
                    rs.getObject(3,LocalTime.class),rs.getObject(4,LocalTime.class)),tenant,item.getDayOfWeek()).stream()
                    .collect(java.util.stream.Collectors.groupingBy(LessonException::date,
                            java.util.stream.Collectors.toMap(LessonException::scheduleId,e -> e)));
            for (var existing : schedules.findByTenantId(tenant)) {
                if (existing.getId().equals(ignoreId) || !existing.getDayOfWeek().equals(item.getDayOfWeek())
                        || !sharesResource(existing,item)) continue;
                LocalDate start = item.getValidFrom().isAfter(existing.getValidFrom()) ? item.getValidFrom() : existing.getValidFrom();
                LocalDate firstClass = start.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(item.getDayOfWeek())));
                if (!applies(item,firstClass) || !applies(existing,firstClass)) continue;
                if (overlaps(item.getStartTime(),item.getEndTime(),existing.getStartTime(),existing.getEndTime()))
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Superposición de aula o docente");
                for (var dated : changes.entrySet()) {
                    if (!applies(item,dated.getKey()) || !applies(existing,dated.getKey())) continue;
                    var incoming = ignoreId == null ? null : dated.getValue().get(ignoreId);
                    var other = dated.getValue().get(existing.getId());
                    if (overlaps(incoming == null ? item.getStartTime() : incoming.startTime(),
                            incoming == null ? item.getEndTime() : incoming.endTime(),
                            other == null ? existing.getStartTime() : other.startTime(),
                            other == null ? existing.getEndTime() : other.endTime()))
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Superposición con un cambio puntual el " + dated.getKey());
                }
            }
        }

        private static boolean overlaps(LocalTime start, LocalTime end, LocalTime otherStart, LocalTime otherEnd) {
            return start != null && otherStart != null && start.isBefore(otherEnd) && otherStart.isBefore(end);
        }

        private static boolean applies(ClassScheduleJpaEntity item, LocalDate date) {
            return !date.isBefore(item.getValidFrom()) && date.isBefore(item.getValidUntil());
        }

        private static LocalDate today() {
            return LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        }
    }

