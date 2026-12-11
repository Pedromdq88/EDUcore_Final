package com.educore.sge.institution.web.academic;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class SpreadsheetAttendanceController {
    private final JdbcTemplate jdbc;

    public SpreadsheetAttendanceController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record Totals(String id, int year, int marks, int full, int half,
                         double excused, double total, Double maximum, boolean countExcused) {}

    @GetMapping("/api/v1/spreadsheet/attendance")
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    public List<Totals> totals(@RequestHeader("X-Institution-Id") String tenant) {
        return jdbc.query("""
            SELECT s.id,s.academic_year,COUNT(a.units),SUM(IF(a.units=2,1,0)),SUM(IF(a.units=1,1,0)),
                   SUM(IF(a.excused,a.units,0))/2,
                   SUM(IF(a.excused AND p.count_excused=0,0,COALESCE(a.units,0)))/2,
                   p.limit_units/2,COALESCE(p.count_excused,1)
            FROM students s
            LEFT JOIN attendance_policies p ON p.tenant_id=s.tenant_id AND p.academic_year=s.academic_year
            LEFT JOIN (SELECT m.student_id,d.academic_year,m.units,m.excused
                       FROM attendance_days d JOIN attendance_marks m ON m.day_id=d.id
                       WHERE d.tenant_id=?) a ON a.student_id=s.id AND a.academic_year=s.academic_year
            WHERE s.tenant_id=?
            GROUP BY s.id,s.academic_year,p.limit_units,p.count_excused
            """, (rs,n) -> new Totals(rs.getString(1),rs.getInt(2),rs.getInt(3),rs.getInt(4),
            rs.getInt(5),rs.getDouble(6),rs.getDouble(7),rs.getObject(8,Double.class),rs.getBoolean(9)), tenant,tenant);
    }
}
