CREATE TABLE classroom_forum_posts (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    author_name VARCHAR(210) NOT NULL,
    kind VARCHAR(10) NOT NULL,
    title VARCHAR(150) NOT NULL,
    body TEXT NOT NULL,
    due_date DATE NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_forum_space (tenant_id, classroom_id, subject_id, academic_year, created_at)
);
