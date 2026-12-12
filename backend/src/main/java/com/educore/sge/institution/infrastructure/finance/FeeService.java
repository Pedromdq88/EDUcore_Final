package com.educore.sge.institution.infrastructure.finance;

import com.educore.sge.institution.infrastructure.repository.SchoolProfileJpaRepository;
import com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository;
import com.educore.sge.shared.validation.RecordValidation;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;

@Service
public class FeeService {
    private static final ZoneId SCHOOL_ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    public static final List<Integer> MONTHS = IntStream.concat(IntStream.of(0), IntStream.rangeClosed(3, 12))
            .boxed().toList();
    private final FeeJpaRepository fees;
    private final SchoolProfileJpaRepository profiles;
    private final StudentJpaRepository students;

    public FeeService(FeeJpaRepository fees, SchoolProfileJpaRepository profiles, StudentJpaRepository students) {
        this.fees = fees;
        this.profiles = profiles;
        this.students = students;
    }

    public record Payment(Integer monthNumber, Boolean paid, Long revision) {}

    @Transactional(readOnly = true)
    public List<FeeJpaEntity> peekStudentFees(String tenant, String studentId, Integer academicYear) {
        int year = validate(tenant, studentId, academicYear, false);
        return schedule(tenant, studentId, year, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<FeeJpaEntity> getStudentFees(String tenant, String studentId, Integer academicYear) {
        int year = validate(tenant, studentId, academicYear, true);
        return schedule(tenant, studentId, year, true);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<FeeJpaEntity> setPayments(String tenant, String studentId, Integer academicYear,
                                         List<Payment> changes, String actor) {
        if (changes == null || changes.isEmpty() || changes.size() > MONTHS.size())
            throw badRequest("Indicá los pagos a modificar.");
        var seen = new HashSet<Integer>();
        for (Payment payment : changes) {
            if (payment == null || payment.monthNumber() == null || payment.paid() == null
                    || !MONTHS.contains(payment.monthNumber()) || !seen.add(payment.monthNumber())) {
                throw badRequest("Revisá los meses y los estados. Cada cuota se puede indicar una sola vez.");
            }
        }
        int year = validate(tenant, studentId, academicYear, true);
        var schedule = schedule(tenant, studentId, year, true);
        var now = LocalDateTime.now(SCHOOL_ZONE);
        for (Payment payment : changes) {
            var fee = schedule.get(MONTHS.indexOf(payment.monthNumber()));
            checkRevision(fee, payment.revision());
        }
        for (Payment payment : changes) {
            var fee = schedule.get(MONTHS.indexOf(payment.monthNumber()));
            if (payment.paid() == (fee.getStatus() == FeeStatus.PAID)) continue;
            setPaid(fee, payment.paid(), actor, now);
            fee.advancePaymentRevision();
        }
        return schedule;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FeeJpaEntity toggleFeePayment(String tenant, String studentId, Integer academicYear,
                                         int monthNumber, long revision, String actor) {
        int index = MONTHS.indexOf(monthNumber);
        if (index < 0) throw badRequest("Mes no válido.");
        int year = validate(tenant, studentId, academicYear, true);
        var fee = schedule(tenant, studentId, year, true).get(index);
        checkRevision(fee, revision);
        fee.advancePaymentRevision();
        setPaid(fee, fee.getStatus() != FeeStatus.PAID, actor, LocalDateTime.now(SCHOOL_ZONE));
        return fee;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateContactEmails(String tenant, String studentId, Integer academicYear,
                                    String receiptEmail, String queryEmail) {
        String receipt = RecordValidation.requiredEmail(receiptEmail, "comprobantes");
        String query = RecordValidation.requiredEmail(queryEmail, "consultas de cuotas");
        int year = validate(tenant, studentId, academicYear, true);
        for (FeeJpaEntity fee : schedule(tenant, studentId, year, true)) {
            fee.setReceiptEmail(receipt);
            fee.setQueryEmail(query);
        }
    }

    private int validate(String tenant, String studentId, Integer year, boolean lock) {
        int active = profiles.findById(tenant).map(p -> p.getAcademicYear()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el perfil escolar."));
        if (year != null && year != active) throw badRequest("Solo se admite el ciclo lectivo activo " + active);
        var student = lock ? students.lockStudent(tenant, studentId)
                : students.findById(studentId).filter(s -> tenant.equals(s.getTenantId()));
        student.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alumno no encontrado en la escuela."));
        return active;
    }

    private List<FeeJpaEntity> schedule(String tenant, String studentId, int year, boolean persist) {
        var existing = new TreeMap<Integer, FeeJpaEntity>();
        for (FeeJpaEntity saved : fees.findByTenantIdAndStudentIdAndAcademicYear(tenant, studentId, year)) {
            if (MONTHS.contains(saved.getMonthNumber())) {
                existing.merge(saved.getMonthNumber(), saved, (first, second) ->
                        second.getStatus() == FeeStatus.PAID ? second : first);
            }
        }
        LocalDate today = LocalDate.now(SCHOOL_ZONE);
        return MONTHS.stream().map(month -> {
            var fee = existing.get(month);
            if (fee == null) {
                fee = new FeeJpaEntity();
                fee.setTenantId(tenant);
                fee.setStudentId(studentId);
                fee.setAcademicYear(year);
                fee.setMonthNumber(month);
                fee.setFeeType(month == 0 ? FeeType.MATRICULA : FeeType.MENSUALIDAD);
                refreshUnpaid(fee, today);
                if (persist) {
                    fee.setId(UUID.randomUUID().toString());
                    fee = fees.save(fee);
                }
            } else {
                if (fee.getDueDate() == null) fee.setDueDate(defaultDue(year, month));
                if (fee.getStatus() != FeeStatus.PAID) refreshUnpaid(fee, today);
            }
            return fee;
        }).toList();
    }

    private static void checkRevision(FeeJpaEntity fee, Long expected) {
        if (expected == null || fee.getPaymentRevision() != expected)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cambió el estado de una cuota. No se guardó ningún cambio. Actualizá el detalle.");
    }

    private static void setPaid(FeeJpaEntity fee, boolean paid, String actor, LocalDateTime now) {
        if (paid && fee.getStatus() != FeeStatus.PAID) {
            fee.setStatus(FeeStatus.PAID);
            fee.setPaymentDate(now);
            fee.setRegisteredByUserId(actor);
        } else if (!paid) {
            refreshUnpaid(fee, now.toLocalDate());
            fee.setPaymentDate(null);
            fee.setRegisteredByUserId(null);
        }
    }

    public static String reportStatus(int year, int month, LocalDate due, LocalDate today) {
        var fee = new FeeJpaEntity();
        fee.setAcademicYear(year);
        fee.setMonthNumber(month);
        fee.setDueDate(due);
        refreshUnpaid(fee, today);
        return fee.getStatus().name();
    }

    private static void refreshUnpaid(FeeJpaEntity fee, LocalDate today) {
        int month = fee.getMonthNumber();
        if (fee.getDueDate() == null) fee.setDueDate(defaultDue(fee.getAcademicYear(), month));
        if (today.isAfter(fee.getDueDate())) {
            fee.setStatus(FeeStatus.OVERDUE);
        } else if (month == 0 || !today.isBefore(LocalDate.of(fee.getAcademicYear(), month, 1))) {
            fee.setStatus(FeeStatus.PENDING);
        } else {
            fee.setStatus(FeeStatus.INACTIVE);
        }
    }

    private static LocalDate defaultDue(int year, int month) {
        return month == 0 ? LocalDate.of(year, 2, 28) : LocalDate.of(year, month, 10);
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
