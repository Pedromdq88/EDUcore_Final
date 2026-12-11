CREATE TABLE classroom_forum_folders (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    parent_id VARCHAR(36),
    name VARCHAR(100) NOT NULL,
    CONSTRAINT fk_forum_folder_parent FOREIGN KEY (parent_id) REFERENCES classroom_forum_folders(id),
    INDEX idx_forum_folder_space (tenant_id, classroom_id, subject_id, academic_year, parent_id)
);

ALTER TABLE classroom_forum_posts
    ADD folder_id VARCHAR(36),
    ADD resource_url VARCHAR(2048),
    ADD file_name VARCHAR(180),
    ADD file_data MEDIUMBLOB,
    ADD CONSTRAINT fk_forum_post_folder FOREIGN KEY (folder_id) REFERENCES classroom_forum_folders(id);

CREATE TABLE classroom_forum_submissions (
    post_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    body TEXT NOT NULL,
    file_name VARCHAR(180),
    file_data MEDIUMBLOB,
    submitted_at TIMESTAMP(6) NOT NULL,
    grade DECIMAL(4,2),
    feedback TEXT,
    reviewed_at TIMESTAMP(6),
    PRIMARY KEY (post_id, student_id),
    CONSTRAINT fk_forum_submission_post FOREIGN KEY (post_id) REFERENCES classroom_forum_posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_forum_submission_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);
