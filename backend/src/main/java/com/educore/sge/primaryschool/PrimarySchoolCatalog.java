package com.educore.sge.primaryschool;

import com.educore.sge.institution.service.ClassroomCatalogService.DefaultClassroom;

import java.util.List;
import java.util.stream.IntStream;

public final class PrimarySchoolCatalog {
    public static final String DISPLAY_NAME = "Nivel Primario";
    public static final List<DefaultClassroom> CLASSROOMS = IntStream.rangeClosed(1, 6)
            .mapToObj(grade -> new DefaultClassroom(grade + "° Grado", grade + 5))
            .toList();

    private PrimarySchoolCatalog() {}
}
