package com.educore.sge.institution.service;

import com.educore.sge.shared.domain.EducationLevel;
import com.educore.sge.primaryschool.PrimarySchoolCatalog;
import com.educore.sge.highschool.HighSchoolCatalog;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class ClassroomCatalogService {
    public record DefaultClassroom(String name, int minimumAge) {}

    private static final List<DefaultClassroom> KINDERGARTEN_DEFAULTS = List.of(
            new DefaultClassroom("Maternal (1-2 años)", 1),
            new DefaultClassroom("Primera sección (3 años)", 3),
            new DefaultClassroom("Segunda sección (4 años)", 4),
            new DefaultClassroom("Tercera sección (5 años)", 5)
    );

    private static final Map<EducationLevel, List<String>> CLASSROOMS = Map.of(
            EducationLevel.JARDIN, List.of(
                    "1° Sección (3 años)",
                    "2° Sección (4 años)",
                    "3° Sección (5 años)"
            ),
            EducationLevel.PRIMARIA, PrimarySchoolCatalog.CLASSROOMS.stream().map(DefaultClassroom::name).toList(),
            EducationLevel.SECUNDARIA, HighSchoolCatalog.CLASSROOMS.stream().map(DefaultClassroom::name).toList()
    );

    public List<DefaultClassroom> getDefaults(EducationLevel level) {
        return switch (level == null ? EducationLevel.JARDIN : level) {
            case JARDIN -> KINDERGARTEN_DEFAULTS;
            case PRIMARIA -> PrimarySchoolCatalog.CLASSROOMS;
            case SECUNDARIA -> HighSchoolCatalog.CLASSROOMS;
        };
    }

    public List<String> getClassroomsForLevel(EducationLevel level) {
        if (level == null) return Collections.emptyList();
        return CLASSROOMS.getOrDefault(level, Collections.emptyList());
    }

    public String getDisplayName(EducationLevel level) {
        if (level == null) return "-";
        return switch (level) {
            case JARDIN -> "Nivel Inicial / Jardín";
            case PRIMARIA -> PrimarySchoolCatalog.DISPLAY_NAME;
            case SECUNDARIA -> HighSchoolCatalog.DISPLAY_NAME;
        };
    }
}
