package com.educore.sge.institution.infrastructure.repository;

import com.educore.sge.institution.infrastructure.entity.TenantJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;

@Repository
public interface TenantJpaRepository extends JpaRepository<TenantJpaEntity, String> {
    Optional<TenantJpaEntity> findBySlug(String slug);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select tenant from TenantJpaEntity tenant where tenant.id = :id")
    Optional<TenantJpaEntity> lockById(String id);

    @Query("select tenant.id from TenantJpaEntity tenant order by tenant.id")
    List<String> findInstitutionIds();
}
