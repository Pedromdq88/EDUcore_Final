-- Regularizar legajos vacíos o duplicados antes de aplicar. Nunca se inventan identificadores.
ALTER TABLE students
  MODIFY legajo_number VARCHAR(50) NOT NULL,
  ADD CONSTRAINT chk_student_legajo CHECK (CHAR_LENGTH(TRIM(legajo_number)) > 0),
  ADD UNIQUE INDEX uq_student_legajo (tenant_id, (LOWER(TRIM(legajo_number))));

CREATE TABLE institutional_audit (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 tenant_id VARCHAR(36) NOT NULL,
 actor_id VARCHAR(36) NOT NULL,
 actor_role VARCHAR(32) NOT NULL,
 operation VARCHAR(10) NOT NULL,
 route VARCHAR(255) NOT NULL,
 entity_id VARCHAR(80),
 occurred_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 INDEX audit_school (tenant_id,id)
);
CREATE TABLE notification_reads (
 tenant_id VARCHAR(36) NOT NULL, account_id VARCHAR(36) NOT NULL,
 event_id VARCHAR(120) NOT NULL, seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY(tenant_id,account_id,event_id)
);
CREATE TABLE leadership_changes (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(36) NOT NULL,
 previous_id VARCHAR(36), successor_id VARCHAR(36) NOT NULL,
 changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 INDEX leadership_school(tenant_id,id)
);

CREATE TABLE campus_drafts (
 tenant_id VARCHAR(36) NOT NULL,
 account_id VARCHAR(36) NOT NULL,
 classroom_id VARCHAR(36) NOT NULL,
 subject_id VARCHAR(36) NOT NULL,
 academic_year INT NOT NULL,
 folder VARCHAR(36) NOT NULL,
 kind VARCHAR(10) NOT NULL,
 title VARCHAR(150) NOT NULL,
 body TEXT NOT NULL,
 resource_url VARCHAR(2048) NOT NULL,
 due_date DATE,
 PRIMARY KEY(tenant_id,account_id,classroom_id,subject_id,academic_year,folder)
);
