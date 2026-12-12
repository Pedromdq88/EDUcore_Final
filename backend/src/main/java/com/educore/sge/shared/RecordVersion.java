package com.educore.sge.shared;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class RecordVersion {
    private RecordVersion() {}

    public static final String MESSAGE =
        "La ficha cambió en otra sesión. No se guardaron tus cambios. Volvé a abrirla para ver la versión actual.";

    public static void check(Long current, Long supplied) {
        if (current == null || !current.equals(supplied)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, MESSAGE);
        }
    }
}
