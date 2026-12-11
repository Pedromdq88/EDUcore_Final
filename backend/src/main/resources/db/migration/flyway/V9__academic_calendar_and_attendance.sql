ALTER TABLE class_schedules ADD COLUMN subject_id VARCHAR(36), ADD COLUMN teacher_id VARCHAR(36);

CREATE TABLE class_schedule_exceptions (
    schedule_id VARCHAR(36) NOT NULL,
    class_date DATE NOT NULL,
    start_time TIME NULL,
    end_time TIME NULL,
    PRIMARY KEY (schedule_id, class_date),
    CONSTRAINT fk_schedule_exception FOREIGN KEY (schedule_id) REFERENCES class_schedules(id) ON DELETE CASCADE
);

CREATE TABLE attendance_policies (
    tenant_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    limit_units SMALLINT UNSIGNED NULL,
    count_excused BOOLEAN NOT NULL,
    PRIMARY KEY (tenant_id, academic_year),
    CONSTRAINT fk_attendance_policy_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

CREATE TABLE attendance_days (
    id VARCHAR(36) PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    shift VARCHAR(20) NOT NULL,
    class_date DATE NOT NULL,
    revision INT NOT NULL,
    UNIQUE KEY uq_attendance_day (tenant_id, classroom_id, shift, class_date),
    INDEX idx_attendance_month (tenant_id, academic_year, class_date),
    CONSTRAINT fk_attendance_day_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

CREATE TABLE attendance_marks (
    day_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    units TINYINT UNSIGNED NOT NULL,
    excused BOOLEAN NOT NULL,
    PRIMARY KEY (day_id, student_id),
    INDEX idx_attendance_student (student_id, day_id),
    CONSTRAINT fk_attendance_marks_day FOREIGN KEY (day_id) REFERENCES attendance_days(id) ON DELETE CASCADE,
    CONSTRAINT chk_attendance_units CHECK (units IN (0, 1, 2))
);

CREATE TABLE attendance_changes (
    day_id VARCHAR(36) NOT NULL,
    revision INT NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    old_units TINYINT UNSIGNED NULL,
    old_excused BOOLEAN NULL,
    units TINYINT UNSIGNED NOT NULL,
    excused BOOLEAN NOT NULL,
    actor_email VARCHAR(190) NOT NULL,
    recorded_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (day_id, revision, student_id),
    CONSTRAINT fk_attendance_changes_day FOREIGN KEY (day_id) REFERENCES attendance_days(id) ON DELETE CASCADE
);
