package com.educore.sge.auth;

import com.educore.sge.campus.ClassroomForumController;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/activity")
public class ActivityController {
    private final JdbcTemplate db;
    private final ClassroomForumController forum;
    public ActivityController(JdbcTemplate db,ClassroomForumController forum){this.db=db;this.forum=forum;}
    private SessionAuthFilter.SessionIdentity identity(Authentication a){
        return (SessionAuthFilter.SessionIdentity)a.getDetails();
    }

    @GetMapping("/sessions")
    public List<Map<String,Object>> sessions(Authentication a,@RequestHeader("Authorization") String token){
        var id=identity(a);
        return db.queryForList("""
            SELECT expires_at AS expiresAt,token_hash=? AS isCurrent FROM auth_sessions
            WHERE tenant_id=? AND user_id=? AND expires_at>CURRENT_TIMESTAMP ORDER BY expires_at DESC
            """,AuthService.hashToken(token.substring(7)),id.tenantId(),id.accountId());
    }

    @DeleteMapping("/sessions/others")
    public int revoke(Authentication a,@RequestHeader("Authorization") String token){
        var id=identity(a);
        return db.update("DELETE FROM auth_sessions WHERE tenant_id=? AND user_id=? AND token_hash<>?",
                id.tenantId(),id.accountId(),AuthService.hashToken(token.substring(7)));
    }

    @GetMapping("/audit")
    @PreAuthorize("hasRole('DIRECTOR')")
    public List<Map<String,Object>> audit(Authentication a,@RequestParam(defaultValue="0") long before){
        return db.queryForList("""
            SELECT e.id,e.occurred_at AS occurredAt,e.actor_role AS actorRole,COALESCE(u.email,e.actor_id) AS actor,
                   e.operation,e.route,e.entity_id AS entityId FROM institutional_audit e
            LEFT JOIN auth_users u ON u.id=e.actor_id AND u.tenant_id=e.tenant_id
            WHERE e.tenant_id=? AND (?=0 OR e.id<?) ORDER BY e.id DESC LIMIT 100
            """,identity(a).tenantId(),before,before);
    }

    public record Draft(String kind, String title, String body, String resourceUrl, LocalDate dueDate) {}

    private SessionAuthFilter.SessionIdentity publisher(Authentication actor, int year, String room, String subject) {
        var id = identity(actor);
        boolean granted = forum.spaces(id.tenantId(), actor).stream().anyMatch(s -> s.canPublish()
                && s.academicYear() == year && s.classroomId().equals(room) && s.subjectId().equals(subject));
        if (!granted) throw new org.springframework.security.access.AccessDeniedException("Materia no asignada");
        return id;
    }

    @GetMapping("/draft/{year}/{room}/{subject}/{folder}")
    @PreAuthorize("hasRole('TEACHER')")
    public List<Draft> draft(Authentication actor, @PathVariable int year, @PathVariable String room,
                             @PathVariable String subject, @PathVariable String folder) {
        var id = publisher(actor, year, room, subject);
        return db.query("""
                SELECT kind,title,body,resource_url,due_date FROM campus_drafts
                WHERE tenant_id=? AND account_id=? AND classroom_id=? AND subject_id=? AND academic_year=? AND folder=?
                """, (rs,i) -> new Draft(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),
                rs.getObject(5,LocalDate.class)),id.tenantId(),id.accountId(),room,subject,year,folder);
    }

    @PutMapping("/draft/{year}/{room}/{subject}/{folder}")
    @PreAuthorize("hasRole('TEACHER')")
    public void saveDraft(Authentication actor, @PathVariable int year, @PathVariable String room,
                          @PathVariable String subject, @PathVariable String folder, @RequestBody Draft d) {
        var id = publisher(actor, year, room, subject);
        if (!folder.matches("[a-zA-Z0-9_-]{1,36}") || d.kind()==null ||
                !Set.of("TASK","CONTENT","NOTICE").contains(d.kind()) ||
                d.title()==null || d.title().length()>150 || d.body()==null || d.body().length()>8000 ||
                d.resourceUrl()==null || d.resourceUrl().length()>2048)
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        db.update("""
                INSERT INTO campus_drafts(tenant_id,account_id,classroom_id,subject_id,academic_year,folder,
                   kind,title,body,resource_url,due_date) VALUES(?,?,?,?,?,?,?,?,?,?,?)
                ON DUPLICATE KEY UPDATE kind=?,title=?,body=?,resource_url=?,due_date=?
                """, id.tenantId(),id.accountId(),room,subject,year,folder,
                d.kind(),d.title(),d.body(),d.resourceUrl(),d.dueDate(),
                d.kind(),d.title(),d.body(),d.resourceUrl(),d.dueDate());
    }

    @DeleteMapping("/draft/{year}/{room}/{subject}/{folder}")
    @PreAuthorize("hasRole('TEACHER')")
    public void discard(Authentication actor,@PathVariable int year,@PathVariable String room,
                        @PathVariable String subject,@PathVariable String folder) {
        var id = publisher(actor, year, room, subject);
        db.update("""
                DELETE FROM campus_drafts
                WHERE tenant_id=? AND account_id=? AND classroom_id=? AND subject_id=? AND academic_year=? AND folder=?
                """,id.tenantId(),id.accountId(),room,subject,year,folder);
    }

    public record Notice(String id,String title,String subject,String kind,Instant created,
                         String roomId,String subjectId,LocalDate due,boolean seen){}
    @GetMapping
    @Transactional(readOnly=true)
    public List<Notice> notices(Authentication a){
        var id=identity(a);
        var result=new ArrayList<Notice>();
        for(var s:forum.spaces(id.tenantId(),a)){
            result.addAll(db.query("""
                SELECT p.id,p.title,p.kind,p.created_at,p.due_date,r.event_id IS NOT NULL
                FROM classroom_forum_posts p LEFT JOIN notification_reads r
                ON r.tenant_id=p.tenant_id AND r.account_id=? AND r.event_id=p.id
                WHERE p.tenant_id=? AND p.classroom_id=? AND p.subject_id=? AND p.academic_year=?
                ORDER BY p.created_at DESC,p.id DESC LIMIT 50
                """,(rs,n)->new Notice(rs.getString(1),rs.getString(2),s.subjectName(),rs.getString(3),
                rs.getTimestamp(4).toInstant(),s.classroomId(),s.subjectId(),rs.getObject(5,LocalDate.class),
                rs.getBoolean(6)),id.accountId(),id.tenantId(),s.classroomId(),s.subjectId(),s.academicYear()));
        }
        return result.stream().sorted(Comparator.comparing(Notice::created).reversed()).toList();
    }
    @PutMapping("/read")
    @Transactional
    public void mark(Authentication a,@RequestBody Set<String> events){
        var id=identity(a);
        var allowed=notices(a).stream().filter(n->!n.seen() && events.contains(n.id())).map(Notice::id).distinct().toList();
        if(!allowed.isEmpty()) db.batchUpdate("""
            INSERT INTO notification_reads(tenant_id,account_id,event_id) VALUES(?,?,?)
            ON DUPLICATE KEY UPDATE seen_at=seen_at
            """,allowed,100,(ps,event)->{
            ps.setString(1,id.tenantId());ps.setString(2,id.accountId());ps.setString(3,event);
        });
    }
}
