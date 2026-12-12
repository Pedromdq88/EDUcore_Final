package com.educore.sge.institution.infrastructure.entity;

import com.educore.sge.shared.BaseInstitutionEntity;
import com.educore.sge.shared.Rol;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Entity
@org.hibernate.annotations.DynamicUpdate
@Table(name = "institution_staff")
public class StaffJpaEntity extends BaseInstitutionEntity {

    @jakarta.persistence.Version
    @Column(name = "edit_version", nullable = false)
    private Long editVersion;

    public Long getEditVersion() { return editVersion; }
    public void setEditVersion(Long editVersion) { this.editVersion = editVersion; }

    @Id
    @Column(name = "id", updatable = false, nullable = false, length = 36)
    private String id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "email", nullable = false, length = 150)
    private String email;

    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    @Column(name = "password", nullable = false, length = 255)
    private String password; // No representa una contraseña de acceso; la API de auth se implementará aparte.

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 50)
    private Rol role;

    @Column(name = "document_number", length = 50)
    private String documentNumber;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "hire_date", nullable = false)
    private LocalDate hireDate;

    @Column(name = "classroom", length = 100)
    private String classroom;

    @Column(name = "status", nullable = false, length = 50)
    private String status = "ACTIVE";

    @Transient
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    private boolean principalDirector;

    @Transient
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    private boolean directorshipRecoveryRequired;

    @Transient
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    private boolean canDeactivate;

    @Transient
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    private boolean canReceiveDirectorship;

    @org.hibernate.annotations.OptimisticLock(excluded = false)
    @OneToMany(mappedBy = "staff", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @com.fasterxml.jackson.annotation.JsonManagedReference
    private List<StaffAssignmentJpaEntity> assignments = new ArrayList<>();

    public List<StaffAssignmentJpaEntity> getAssignments() {
        if (this.assignments == null) {
            this.assignments = new ArrayList<>();
        }
        return this.assignments;
    }

    public void setAssignments(List<StaffAssignmentJpaEntity> assignments) {
        this.assignments = assignments;
    }


}
