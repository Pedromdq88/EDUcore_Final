package com.educore.sge.institution.web.records;

import com.educore.sge.institution.infrastructure.entity.JudicialRestrictionJpaEntity;
import com.educore.sge.institution.infrastructure.repository.JudicialRestrictionJpaRepository;
import com.educore.sge.kindergarten.infrastructure.entity.StudentJpaEntity;
import com.educore.sge.kindergarten.infrastructure.repository.StudentJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JudicialRestrictionControllerTest {
    @Test
    void documentTypeControlsTheAllowedNumberFormat() {
        var students = mock(StudentJpaRepository.class);
        var student = new StudentJpaEntity();
        student.setTenantId("school");
        when(students.findById("student")).thenReturn(Optional.of(student));
        var restrictions = mock(JudicialRestrictionJpaRepository.class);
        var controller = new JudicialRestrictionController(restrictions, students);
        var input = new JudicialRestrictionJpaEntity();
        input.setFirstName("Ana");
        input.setLastName("Pérez");
        input.setDescription("Restricción de retiro");
        input.setDocumentNumber("ab12345");
        input.setDocumentType("DNI");
        assertThrows(ResponseStatusException.class, () -> controller.addRestriction("school", "student", input));
        input.setDocumentType("Inventado");
        assertThrows(ResponseStatusException.class, () -> controller.addRestriction("school", "student", input));
        input.setDocumentType("PASAPORTE");
        input.setFirstName("Ana2");
        assertThrows(ResponseStatusException.class, () -> controller.addRestriction("school", "student", input));
        input.setFirstName("Ana");
        assertEquals(200, controller.addRestriction("school", "student", input).getStatusCode().value());
        assertEquals("AB12345", input.getDocumentNumber());
        verify(restrictions).save(any(JudicialRestrictionJpaEntity.class));
    }
}
