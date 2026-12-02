package com.educore.sge.highschool;

import com.educore.sge.institution.service.ClassroomCatalogService.DefaultClassroom;

import java.util.List;
import java.util.stream.IntStream;

public final class HighSchoolCatalog {
    public static final String DISPLAY_NAME = "Nivel Secundario";
    public static final List<DefaultClassroom> CLASSROOMS = IntStream.rangeClosed(1, 6)
            .mapToObj(year -> new DefaultClassroom(year + "° Año", year + 11))
            .toList();

    private HighSchoolCatalog() {}
}
