package com.educore.sge.institution.web.staff;

import com.educore.sge.institution.infrastructure.entity.StaffAssignmentJpaEntity;
import com.educore.sge.auth.AuthService;
import com.educore.sge.auth.StaffLeadership;
import com.educore.sge.institution.infrastructure.entity.StaffJpaEntity;
import com.educore.sge.institution.infrastructure.repository.PortfolioJpaRepository;
import com.educore.sge.institution.infrastructure.repository.StaffJpaRepository;
import com.educore.sge.institution.persistence.StaffHistoryJpaEntity;
import com.educore.sge.institution.persistence.StaffHistoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/institution/staff")
public class StaffController {

    private final StaffJpaRepository staffRepository;
    private final StaffHistoryRepository staffHistoryRepository;
    private final PortfolioJpaRepository portfolioRepository;
    private final AuthService authService;
    private final StaffLeadership leadership;

    public StaffController(StaffJpaRepository staffRepository,
                           StaffHistoryRepository staffHistoryRepository,
                           PortfolioJpaRepository portfolioRepository, AuthService authService, StaffLeadership leadership) {
        this.staffRepository = staffRepository;
        this.staffHistoryRepository = staffHistoryRepository;
        this.portfolioRepository = portfolioRepository;
        this.authService = authService;
        this.leadership = leadership;
    }

    @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
    @GetMapping
    public List<StaffJpaEntity> getAllStaff(
            @RequestHeader("X-Institution-Id") String institutionId) {
        var context = leadership.read(institutionId);
        return staffRepository.findAllByTenantId(institutionId).stream()
                .map(staff -> leadership.decorate(context, staff)).toList();
    }

    @PreAuthorize("hasAnyRole('DIRECTOR', 'ADMINISTRATIVE')")
    @GetMapping("/{id}")
    public StaffJpaEntity getStaffById(
            @RequestHeader("X-Institution-Id") String institutionId,
            @PathVariable String id) {
        return leadership.decorate(leadership.read(institutionId), findStaff(institutionId, id));
    }

    private StaffJpaEntity findStaff(String institutionId, String id) {
        StaffJpaEntity staff = staffRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Personal no encontrado"));

        if (!institutionId.equals(staff.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso sobre personal de otra institución.");
        }
        return staff;
    }

    private void validateStaffDuplicates(String tenantId, String currentId, StaffJpaEntity candidate) {
        String email = com.educore.sge.shared.validation.RecordValidation.requiredEmail(candidate.getEmail(), "personal");
        candidate.setEmail(email);
        String dni = com.educore.sge.shared.validation.RecordValidation.comparableDni(candidate.getDocumentNumber());
        for (StaffJpaEntity other : staffRepository.findAllByTenantId(tenantId)) {
            if (other.getId().equals(currentId)) continue;
            if (email.equalsIgnoreCase(other.getEmail()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe personal con ese correo electrónico.");
            if (!dni.isEmpty() && dni.equals(
                com.educore.sge.shared.validation.RecordValidation.comparableDni(other.getDocumentNumber())))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe personal con ese DNI.");
        }
    }

    @Transactional
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    @PostMapping
    public StaffJpaEntity createStaff(
            @RequestHeader(value = "X-Institution-Id") String institutionId,
            @RequestBody StaffJpaEntity staff) {

        if (institutionId == null || institutionId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Operación rechazada: No se especificó la institución escolar (X-Institution-Id)");
        }
        var context = leadership.lock(institutionId);
        leadership.requireDirectorPermission(context, null, staff.getRole());

        if (staff.getFirstName() == null || staff.getFirstName().isBlank() ||
            staff.getLastName() == null || staff.getLastName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nombre y apellido son obligatorios.");
        }
        if (staff.getHireDate() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fecha de alta obligatoria.");
        }
        staff.setDocumentNumber(com.educore.sge.shared.validation.RecordValidation.requiredDni(staff.getDocumentNumber(), "personal"));
        staff.setPhone(com.educore.sge.shared.validation.RecordValidation.optionalPhone(staff.getPhone(), "personal"));
        validateStaffDuplicates(institutionId, null, staff);
        staff.setEditVersion(null);
        staff.setId(UUID.randomUUID().toString());

        staff.setTenantId(institutionId);
        staff.setStatus("ACTIVE");
        if (staff.getPassword() == null || staff.getPassword().isBlank()) {
            staff.setPassword("DISABLED_" + UUID.randomUUID());
        }

        if (staff.getAssignments() != null) {
            for (StaffAssignmentJpaEntity asg : staff.getAssignments()) {
                if (asg.getId() == null || asg.getId().isBlank()) {
                    asg.setId(UUID.randomUUID().toString());
                }
                asg.setTenantId(institutionId);
                asg.setStaff(staff);
            }
        }

        StaffJpaEntity saved = staffRepository.save(staff);
        leadership.preservePrincipalBeforeAddingDirector(context, saved.getRole());
        authService.provisionStaffAccount(saved);
        return saved;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    @PutMapping("/{id}")
    public StaffJpaEntity updateStaff(
            @RequestHeader("X-Institution-Id") String institutionId,
            @PathVariable String id,
            @RequestBody StaffJpaEntity updated) {

        var context = leadership.lock(institutionId);
        StaffJpaEntity existing = findStaff(institutionId, id);
        leadership.requireRoleChange(context, existing, updated.getRole());
        com.educore.sge.shared.RecordVersion.check(existing.getEditVersion(),updated.getEditVersion());

        if (updated.getFirstName() == null || updated.getFirstName().isBlank() ||
            updated.getLastName() == null || updated.getLastName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nombre y apellido son obligatorios.");
        }
        updated.setDocumentNumber(com.educore.sge.shared.validation.RecordValidation.requiredDni(updated.getDocumentNumber(), "personal"));
        updated.setPhone(com.educore.sge.shared.validation.RecordValidation.optionalPhone(updated.getPhone(), "personal"));
        validateStaffDuplicates(institutionId, id, updated);
        existing.setFirstName(updated.getFirstName());
        existing.setLastName(updated.getLastName());
        existing.setEmail(updated.getEmail());
        existing.setRole(updated.getRole());
        existing.setClassroom(updated.getClassroom());

        if (updated.getDocumentNumber() != null) existing.setDocumentNumber(updated.getDocumentNumber());
        if (updated.getPhone() != null) existing.setPhone(updated.getPhone());
        if (updated.getHireDate() != null) existing.setHireDate(updated.getHireDate());

        existing.getAssignments().clear();
        if (updated.getAssignments() != null && !updated.getAssignments().isEmpty()) {
            for (StaffAssignmentJpaEntity asg : updated.getAssignments()) {
                StaffAssignmentJpaEntity nuevaAsg = new StaffAssignmentJpaEntity();
                nuevaAsg.setId(asg.getId() != null && !asg.getId().isBlank() ? asg.getId() : UUID.randomUUID().toString());
                nuevaAsg.setSubject(asg.getSubject());
                nuevaAsg.setClassroom(asg.getClassroom());
                nuevaAsg.setShift(asg.getShift());
                nuevaAsg.setIsClassroomTeacher(asg.getIsClassroomTeacher() != null ? asg.getIsClassroomTeacher() : false);
                nuevaAsg.setTenantId(institutionId);
                nuevaAsg.setStaff(existing);
                existing.getAssignments().add(nuevaAsg);
            }
        }

        StaffJpaEntity saved = staffRepository.save(existing);
        leadership.preservePrincipalBeforeAddingDirector(context, saved.getRole());
        authService.provisionStaffAccount(saved);
        return saved;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    @PostMapping("/{id}/activate-account")
    public java.util.Map<String,String> activateAccount(@RequestHeader("X-Institution-Id") String tenantId,@PathVariable String id){
        var context = leadership.lock(tenantId);
        StaffJpaEntity staff = findStaff(tenantId, id);
        leadership.requireRoleChange(context, staff, staff.getRole());
        if(!"ACTIVE".equalsIgnoreCase(staff.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"El personal está dado de baja.");
        boolean created=authService.provisionStaffAccount(staff);
        return java.util.Map.of("status",created?"CREATED":"EXISTS","email",staff.getEmail());
    }

    public record TransferConfirmation(String expectedEmail, String confirmation) {}

    @Transactional
    @PreAuthorize("hasRole('DIRECTOR')")
    @PostMapping("/{id}/principal-director")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transferDirectorship(@RequestHeader("X-Institution-Id") String institutionId,
                                     @PathVariable String id, @RequestBody TransferConfirmation confirmation) {
        var context = leadership.lock(institutionId);
        leadership.transfer(context, findStaff(institutionId, id), confirmation.expectedEmail(), confirmation.confirmation());
    }

    @Transactional
    @PreAuthorize("hasAnyRole('DIRECTOR','ADMINISTRATIVE')")
    @PostMapping("/{id}/baja")
    public void darDeBajaStaff(
            @RequestHeader("X-Institution-Id") String institutionId,
            @PathVariable String id) {

        var context = leadership.lock(institutionId);
        StaffJpaEntity staff = findStaff(institutionId, id);
        leadership.requireDeactivation(context, staff);

        // 1. Guardar en la tabla histórica
        StaffHistoryJpaEntity historico = new StaffHistoryJpaEntity(
                staff.getId(),
                institutionId,
                staff.getFirstName(),
                staff.getLastName(),
                staff.getEmail(),
                staff.getRole() != null ? staff.getRole().name() : "STAFF",
                staff.getHireDate(),
                LocalDate.now()
        );
        staffHistoryRepository.save(historico);

        // 2. Limpiar registros relacionados para no romper la foreign key de MySQL
        var portfolios = portfolioRepository.findAllByTenantIdAndStaffIdOrderByActivityDateDesc(institutionId, staff.getId());
        if (portfolios != null && !portfolios.isEmpty()) {
            portfolioRepository.deleteAll(portfolios);
        }

        if (staff.getAssignments() != null) {
            staff.getAssignments().clear();
            staffRepository.saveAndFlush(staff);
        }

        authService.disableStaffAccount(institutionId, id);

        // 3. Eliminar el registro del personal
        staffRepository.delete(staff);
    }
}
