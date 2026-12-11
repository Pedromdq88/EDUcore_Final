ALTER TABLE class_schedules ADD COLUMN valid_from DATE, ADD COLUMN valid_until DATE;

UPDATE class_schedules s LEFT JOIN school_profiles p ON p.tenant_id=s.tenant_id
SET s.valid_from=MAKEDATE(COALESCE(p.academic_year,YEAR(UTC_TIMESTAMP() - INTERVAL 3 HOUR)),1),
    s.valid_until=MAKEDATE(COALESCE(p.academic_year,YEAR(UTC_TIMESTAMP() - INTERVAL 3 HOUR))+1,1);

ALTER TABLE class_schedules
    MODIFY valid_from DATE NOT NULL,
    MODIFY valid_until DATE NOT NULL,
    ADD CONSTRAINT chk_class_schedule_validity CHECK (valid_from<valid_until);
