package com.educore.sge.institution.infrastructure.repository;

import com.educore.sge.institution.infrastructure.entity.SchoolChangeTicketJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SchoolChangeTicketJpaRepository extends JpaRepository<SchoolChangeTicketJpaEntity, String> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select t from SchoolChangeTicketJpaEntity t where t.id = ?1")
    java.util.Optional<SchoolChangeTicketJpaEntity> findForUpdate(String id);

    List<SchoolChangeTicketJpaEntity> findAllByTenantIdAndStatusOrderByCreatedAtDesc(String tenantId, String status);
}