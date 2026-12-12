package com.educore.sge.auth;

import com.educore.sge.campus.ClassroomForumController;
import com.educore.sge.institution.infrastructure.finance.FeeService;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
public class StatisticsController {
    private final JdbcTemplate db;
    private final RoleScopeService scopes;
    private final ClassroomForumController forum;

    public StatisticsController(JdbcTemplate db, RoleScopeService scopes, ClassroomForumController forum) {
        this.db=db;
        this.scopes=scopes;
        this.forum=forum;
    }

    record Row(String id,String name,String room,Integer reports,Double absences,Integer submissions,
               Integer paid,Integer pending,Integer overdue,Integer future,List<Integer> overdueMonths) {}
    record Summary(int year,List<Row> rows,Map<String,Integer> metrics) {}
    record Payment(String student,int month,String status,LocalDate due) {}

    @GetMapping("/api/v1/auth/statistics")
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE','TEACHER','PRECEPTOR','STUDENT','TUTOR')")
    @Transactional(readOnly=true)
    public Summary statistics(Authentication actor) {
        String tenant=((SessionAuthFilter.SessionIdentity)actor.getDetails()).tenantId();
        int year=db.queryForObject("SELECT academic_year FROM school_profiles WHERE tenant_id=?",Integer.class,tenant);
        var metrics=new LinkedHashMap<String,Integer>();
        if (scopes.is(actor,"TEACHER")) {
            var spaces=forum.spaces(tenant,actor);
            int tasks=0,received=0,reviewed=0;
            for (var space:spaces.stream().distinct().toList()) {
                int[] counts=db.queryForObject("""
                    SELECT COUNT(DISTINCT p.id),COUNT(s.student_id),COUNT(s.reviewed_at)
                    FROM classroom_forum_posts p LEFT JOIN classroom_forum_submissions s ON s.post_id=p.id
                    WHERE p.tenant_id=? AND p.academic_year=? AND p.classroom_id=? AND p.subject_id=? AND p.kind='TASK'
                    """,(r,i)->new int[]{r.getInt(1),r.getInt(2),r.getInt(3)},tenant,year,space.classroomId(),space.subjectId());
                tasks+=counts[0]; received+=counts[1]; reviewed+=counts[2];
            }
            metrics.put("Espacios asignados",spaces.size());
            metrics.put("Tareas del aula",tasks);
            metrics.put("Entregas recibidas",received);
            metrics.put("Por corregir",received-reviewed);
            return new Summary(year,List.of(),metrics);
        }
        boolean student=scopes.is(actor,"STUDENT"), tutor=scopes.is(actor,"TUTOR");
        boolean finance=tutor || scopes.is(actor,"DIRECTOR") || scopes.is(actor,"ADMINISTRATIVE");
        var args=new ArrayList<Object>(List.of(tenant,year));
        String filter=" WHERE s.tenant_id=? AND s.academic_year=? AND s.status='ACTIVE'";
        if (student) {
            filter+=" AND s.id=?";
            args.add(scopes.verifiedStudentId(actor,tenant));
        } else if (tutor) {
            filter+=" AND EXISTS(SELECT 1 FROM student_tutors st WHERE st.student_id=s.id AND st.tutor_id=?)";
            args.add(scopes.verifiedTutorId(actor,tenant));
        }
        var fees=new HashMap<String,Map<Integer,Payment>>();
        if (finance) {
            db.query("""
                SELECT f.student_id,f.month_number,f.status,f.due_date FROM students s JOIN student_fees f
                ON f.student_id=s.id AND f.tenant_id=s.tenant_id AND f.academic_year=s.academic_year
                """+filter,(r,i)->new Payment(r.getString(1),r.getInt(2),r.getString(3),r.getObject(4,LocalDate.class)),
                args.toArray()).forEach(p->fees.computeIfAbsent(p.student(),k->new HashMap<>())
                    .merge(p.month(),p,(a,b)->"PAID".equals(b.status())?b:a));
        }
        LocalDate today=LocalDate.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        var rows=db.query("""
            SELECT s.id,CONCAT(s.last_name,', ',s.first_name),CONCAT_WS(' · ',COALESCE(s.classroom,'Sin aula'),s.student_shift),
            (SELECT COUNT(DISTINCT r.period_id) FROM report_cards r JOIN gradebook_periods p ON p.id=r.period_id
                WHERE r.student_id=s.id AND p.tenant_id=s.tenant_id AND p.academic_year=s.academic_year),
            (SELECT COALESCE(SUM(m.units),0) FROM attendance_marks m JOIN attendance_days d ON d.id=m.day_id
                WHERE m.student_id=s.id AND d.tenant_id=s.tenant_id AND d.academic_year=s.academic_year AND m.units>0),
            (SELECT COUNT(*) FROM classroom_forum_submissions b JOIN classroom_forum_posts p ON p.id=b.post_id
                WHERE b.student_id=s.id AND p.tenant_id=s.tenant_id AND p.academic_year=s.academic_year)
            FROM students s
            """+filter+" ORDER BY s.last_name,s.first_name,s.id",(r,i)->{
            var saved=fees.getOrDefault(r.getString(1),Map.of());
            int paid=0,pending=0,future=0;
            var late=new ArrayList<Integer>();
            if(finance) for(int m:FeeService.MONTHS) {
                Payment p=saved.get(m);
                if(p!=null && "PAID".equals(p.status())) {paid++;continue;}
                switch(FeeService.reportStatus(year,m,p==null?null:p.due(),today)) {
                    case "OVERDUE" -> late.add(m);
                    case "PENDING" -> pending++;
                    default -> future++;
                }
            }
            return new Row(r.getString(1),r.getString(2),r.getString(3),r.getInt(4),r.getInt(5)/2.0,r.getInt(6),
                finance?paid:null,finance?pending:null,finance?late.size():null,finance?future:null,finance?late:null);
        },args.toArray());
        if(scopes.is(actor,"DIRECTOR") || scopes.is(actor,"ADMINISTRATIVE")) {
            metrics.put("Cursos cerrados por período",db.queryForObject("""
                SELECT COUNT(*) FROM gradebook_closures c JOIN gradebook_periods p ON p.id=c.period_id
                WHERE p.tenant_id=? AND p.academic_year=? AND c.closed=1 AND NOT EXISTS
                (SELECT 1 FROM gradebook_closures n WHERE n.period_id=c.period_id AND n.classroom_id=c.classroom_id
                AND n.shift=c.shift AND n.revision>c.revision)
                """,Integer.class,tenant,year));
        }
        return new Summary(year,rows,metrics);
    }
}
