CREATE TABLE IF NOT EXISTS classroom_post_edits (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    post_id VARCHAR(36) NOT NULL,
    edited_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    editor_staff_id VARCHAR(36) NOT NULL,
    editor_name VARCHAR(220) NOT NULL,
    changes_json JSON NOT NULL,
    INDEX idx_post_edits_space (tenant_id, classroom_id, subject_id, academic_year, post_id, id)
);
