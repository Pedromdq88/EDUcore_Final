CREATE TABLE gradebook_periods (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    name VARCHAR(70) NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    UNIQUE KEY uq_gradebook_period (tenant_id, academic_year, name),
    CONSTRAINT fk_gradebook_period_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

CREATE TABLE gradebook_evaluations (
    id VARCHAR(36) PRIMARY KEY,
    period_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    shift VARCHAR(20) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    source_post_id VARCHAR(36),
    title VARCHAR(150) NOT NULL,
    assessed_on DATE NOT NULL,
    UNIQUE KEY uq_gradebook_task_shift (source_post_id, shift),
    INDEX idx_gradebook_sheet (period_id, classroom_id, shift, subject_id),
    CONSTRAINT fk_gradebook_evaluation_period FOREIGN KEY (period_id) REFERENCES gradebook_periods(id) ON DELETE CASCADE,
    CONSTRAINT fk_gradebook_evaluation_task FOREIGN KEY (source_post_id) REFERENCES classroom_forum_posts(id) ON DELETE CASCADE
);

CREATE TABLE gradebook_marks (
    evaluation_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    grade DECIMAL(4,2) NOT NULL,
    PRIMARY KEY (evaluation_id, student_id),
    CONSTRAINT chk_gradebook_mark CHECK (grade BETWEEN 0 AND 10),
    CONSTRAINT fk_gradebook_mark_evaluation FOREIGN KEY (evaluation_id) REFERENCES gradebook_evaluations(id) ON DELETE CASCADE
);

CREATE TABLE gradebook_remarks (
    period_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    shift VARCHAR(20) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    remark VARCHAR(1000) NOT NULL,
    PRIMARY KEY (period_id, classroom_id, shift, subject_id, student_id),
    CONSTRAINT fk_gradebook_remark_period FOREIGN KEY (period_id) REFERENCES gradebook_periods(id) ON DELETE CASCADE
);

CREATE TABLE report_cards (
    id VARCHAR(36) PRIMARY KEY,
    period_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    student_name VARCHAR(210) NOT NULL,
    classroom_name VARCHAR(255) NOT NULL,
    shift VARCHAR(20) NOT NULL,
    version INT NOT NULL,
    published_by VARCHAR(190) NOT NULL,
    published_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_report_card_version (period_id, student_id, version),
    INDEX idx_report_card_student (student_id, period_id),
    CONSTRAINT fk_report_card_period FOREIGN KEY (period_id) REFERENCES gradebook_periods(id) ON DELETE CASCADE
);

CREATE TABLE report_card_subjects (
    report_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    subject_name VARCHAR(100) NOT NULL,
    grade DECIMAL(4,2),
    graded_count INT NOT NULL,
    pending_count INT NOT NULL,
    remark VARCHAR(1000),
    PRIMARY KEY (report_id, subject_id),
    CONSTRAINT fk_report_card_subject_report FOREIGN KEY (report_id) REFERENCES report_cards(id) ON DELETE CASCADE
);

CREATE TABLE report_card_assessments (
    report_id VARCHAR(36) NOT NULL,
    subject_id VARCHAR(36) NOT NULL,
    evaluation_id VARCHAR(36) NOT NULL,
    title VARCHAR(150) NOT NULL,
    assessed_on DATE NOT NULL,
    grade DECIMAL(4,2),
    PRIMARY KEY (report_id, subject_id, evaluation_id),
    CONSTRAINT fk_report_assessment_subject FOREIGN KEY (report_id, subject_id)
        REFERENCES report_card_subjects(report_id, subject_id) ON DELETE CASCADE
);
