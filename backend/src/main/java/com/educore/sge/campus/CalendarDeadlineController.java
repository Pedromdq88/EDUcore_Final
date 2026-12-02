package com.educore.sge.campus;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/calendar/deadlines")
public class CalendarDeadlineController {
    private final ClassroomForumController forum;
    private final JdbcTemplate jdbc;

    public CalendarDeadlineController(ClassroomForumController forum, JdbcTemplate jdbc) {
        this.forum = forum;
        this.jdbc = jdbc;
    }

    public record Deadline(String id, String roomId, String subject, String title, LocalDate date) {}

    @GetMapping
    @Transactional(readOnly = true)
    public List<Deadline> deadlines(@RequestHeader("X-Institution-Id") String tenant, Authentication actor) {
        return forum.spaces(tenant, actor).stream().flatMap(space -> jdbc.query("""
                SELECT id,title,due_date FROM classroom_forum_posts WHERE tenant_id=? AND classroom_id=? AND subject_id=?
                  AND academic_year=? AND kind='TASK' AND due_date IS NOT NULL ORDER BY due_date,id
                """,(rs,n) -> new Deadline(rs.getString(1),space.classroomId(),space.subjectName(),
                rs.getString(2),rs.getObject(3,LocalDate.class)),tenant,space.classroomId(),space.subjectId(),
                space.academicYear()).stream()).toList();
    }
}
