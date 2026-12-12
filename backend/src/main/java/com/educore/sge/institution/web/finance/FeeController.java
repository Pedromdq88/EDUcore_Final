package com.educore.sge.institution.web.finance;

import com.educore.sge.institution.infrastructure.finance.FeeService;
import com.educore.sge.institution.infrastructure.finance.FeeJpaEntity;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/students/{studentId}/fees")
public class FeeController {

    private final FeeService feeService;
    private final com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository students;
    private final com.educore.sge.auth.RoleScopeService scopes;

    public FeeController(FeeService feeService,
            com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository students,
            com.educore.sge.auth.RoleScopeService scopes) {
        this.feeService = feeService; this.students = students; this.scopes = scopes;
    }

    @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE', 'TUTOR')")
    @GetMapping
    public ResponseEntity<List<FeeJpaEntity>> getStudentFees(
            @RequestHeader("X-Institution-Id") String institutionId,
            @PathVariable String studentId,
            @RequestParam(required = false) Integer academicYear,
            org.springframework.security.core.Authentication authentication) {
        boolean tutor = scopes.is(authentication, "TUTOR");
        if (tutor && !students.existsByIdAndTutorsId(studentId, scopes.verifiedTutorId(authentication, institutionId)))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Alumno no vinculado a la cuenta.");
        return ResponseEntity.ok(tutor ? feeService.peekStudentFees(institutionId, studentId, academicYear) : feeService.getStudentFees(institutionId, studentId, academicYear));
    }

    @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
    @PostMapping("/toggle")
    public ResponseEntity<FeeJpaEntity> togglePayment(
            @RequestHeader("X-Institution-Id") String institutionId,
            @PathVariable String studentId,
            @RequestParam(required = false) Integer academicYear,
            @RequestParam int monthNumber, @RequestParam long revision,
            Principal principal) {
        String currentUserId = principal != null ? principal.getName() : "ADMIN";
        return ResponseEntity.ok(feeService.toggleFeePayment(institutionId, studentId, academicYear, monthNumber, revision, currentUserId));
    }

    @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
    @PutMapping("/payments")
    public List<FeeJpaEntity> savePayments(@RequestHeader("X-Institution-Id") String institutionId,
            @PathVariable String studentId, @RequestParam(required = false) Integer academicYear,
            @RequestBody List<FeeService.Payment> payments, Principal principal) {
        return feeService.setPayments(institutionId, studentId, academicYear, payments, principal.getName());
    }

    @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
    @PutMapping("/emails")
    public ResponseEntity<Void> updateEmails(
            @RequestHeader("X-Institution-Id") String institutionId,
            @PathVariable String studentId,
            @RequestParam(required = false) Integer academicYear,
            @RequestBody Map<String, String> body) {
        feeService.updateContactEmails(institutionId, studentId, academicYear, body.get("receiptEmail"), body.get("queryEmail"));
        return ResponseEntity.ok().build();
    }
}
