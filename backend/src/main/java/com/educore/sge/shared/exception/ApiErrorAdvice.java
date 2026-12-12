package com.educore.sge.shared.exception;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

/** Errores de reglas de negocio legibles en el formulario Angular. */
@RestControllerAdvice
public class ApiErrorAdvice {
    @ExceptionHandler({org.springframework.dao.OptimisticLockingFailureException.class,
            jakarta.persistence.OptimisticLockException.class})
    public ResponseEntity<Map<String,Object>> staleRecord(Exception failure) {
        return responseStatus(new ResponseStatusException(HttpStatus.CONFLICT, com.educore.sge.shared.RecordVersion.MESSAGE));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> accountConflict(DataIntegrityViolationException ex) {
        for (Throwable cause = ex.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                String key = violation.getConstraintName();
                if (key != null && (key.equals("uk_auth_users_tenant_email")
                        || key.endsWith(".uk_auth_users_tenant_email"))) {
                    return responseStatus(new ResponseStatusException(HttpStatus.CONFLICT,
                            "Este correo ya pertenece a otra cuenta de la institución."));
                }
            }
        }
        throw ex;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> responseStatus(ResponseStatusException ex) {
        if (com.educore.sge.shared.RecordVersion.MESSAGE.equals(ex.getReason()))
            return ResponseEntity.status(ex.getStatusCode()).body(Map.of(
                "status",409,"code","STALE_RECORD","message",ex.getReason()));
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of(
            "status", ex.getStatusCode().value(),
            "message", ex.getReason() == null ? "No se pudo completar la operación." : ex.getReason()
        ));
    }
}
