CREATE TABLE academic_enrollment_history (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tenant_id VARCHAR(36) NOT NULL,
    student_id VARCHAR(36) NOT NULL,
    classroom_id VARCHAR(36) NOT NULL,
    academic_year INT NOT NULL,
    shift VARCHAR(20) NOT NULL,
    starts_on DATE NOT NULL,
    ends_before DATE NULL,
    INDEX idx_enrollment_roster (tenant_id,classroom_id,academic_year,shift,starts_on,ends_before),
    INDEX idx_enrollment_student (tenant_id,student_id,ends_before),
    CONSTRAINT fk_enrollment_hist_tenant FOREIGN KEY (tenant_id) REFERENCES tenants(id) ON DELETE CASCADE
);

-- Existing enrollments become authoritative from migration day. Earlier saved marks stay in attendance_marks.
INSERT INTO academic_enrollment_history (tenant_id,student_id,classroom_id,academic_year,shift,starts_on)
SELECT current_room.tenant_id,current_room.id,current_room.room_id,current_room.academic_year,
       current_room.student_shift,GREATEST(MAKEDATE(current_room.academic_year,1),DATE(UTC_TIMESTAMP() - INTERVAL 3 HOUR))
FROM (
    SELECT s.tenant_id,s.id,s.academic_year,s.student_shift,
        (SELECT c.id FROM institution_classrooms_config c WHERE c.tenant_id=s.tenant_id AND c.name=s.classroom
          AND c.shift IN (s.student_shift,'AMBOS') ORDER BY (c.shift=s.student_shift) DESC,c.id LIMIT 1) AS room_id
    FROM students s WHERE s.status='ACTIVE' AND s.student_shift IN ('MANANA','TARDE')
) current_room WHERE current_room.room_id IS NOT NULL;

DELIMITER $$
CREATE PROCEDURE sync_academic_enrollment(
    IN school_id VARCHAR(36), IN pupil_id VARCHAR(36), IN room_name VARCHAR(100),
    IN school_year INT, IN school_shift VARCHAR(20), IN pupil_status VARCHAR(20))
BEGIN
    DECLARE room_id VARCHAR(36);
    DECLARE effective_date DATE;
    SET effective_date = DATE(UTC_TIMESTAMP() - INTERVAL 3 HOUR);
    SET room_id = NULL;
    IF pupil_status = 'ACTIVE' AND school_shift IN ('MANANA','TARDE') THEN
        SET room_id = (SELECT c.id FROM institution_classrooms_config c WHERE c.tenant_id=school_id
                       AND c.name=room_name AND c.shift IN (school_shift,'AMBOS')
                       ORDER BY (c.shift=school_shift) DESC,c.id LIMIT 1);
    END IF;
    UPDATE academic_enrollment_history h
    SET ends_before=GREATEST(h.starts_on,effective_date)
    WHERE h.tenant_id=school_id AND h.student_id=pupil_id AND h.ends_before IS NULL
      AND (room_id IS NULL OR h.classroom_id<>room_id OR h.academic_year<>school_year OR h.shift<>school_shift);
    IF room_id IS NOT NULL AND NOT EXISTS (
        SELECT 1 FROM academic_enrollment_history h WHERE h.tenant_id=school_id AND h.student_id=pupil_id
          AND h.ends_before IS NULL AND h.classroom_id=room_id AND h.academic_year=school_year AND h.shift=school_shift
    ) THEN
        INSERT INTO academic_enrollment_history (tenant_id,student_id,classroom_id,academic_year,shift,starts_on)
        VALUES (school_id,pupil_id,room_id,school_year,school_shift,GREATEST(effective_date,MAKEDATE(school_year,1)));
    END IF;
END$$

CREATE TRIGGER student_enrollment_after_insert AFTER INSERT ON students FOR EACH ROW
BEGIN
    CALL sync_academic_enrollment(NEW.tenant_id,NEW.id,NEW.classroom,NEW.academic_year,NEW.student_shift,NEW.status);
END$$

CREATE TRIGGER student_enrollment_after_update AFTER UPDATE ON students FOR EACH ROW
BEGIN
    IF NOT (OLD.classroom <=> NEW.classroom) OR NOT (OLD.student_shift <=> NEW.student_shift)
       OR NOT (OLD.academic_year <=> NEW.academic_year) OR NOT (OLD.status <=> NEW.status) THEN
        CALL sync_academic_enrollment(NEW.tenant_id,NEW.id,NEW.classroom,NEW.academic_year,NEW.student_shift,NEW.status);
    END IF;
END$$
DELIMITER ;
