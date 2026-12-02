CREATE TABLE student_accounts (
    tenant_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    auth_user_id VARCHAR(36) NULL,
    personal_email VARCHAR(190) NULL,
    PRIMARY KEY (tenant_id, student_id),
    UNIQUE KEY uq_student_account_user (auth_user_id),
    CONSTRAINT fk_student_account_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    CONSTRAINT fk_student_account_user FOREIGN KEY (auth_user_id) REFERENCES auth_users(id) ON DELETE CASCADE
);
