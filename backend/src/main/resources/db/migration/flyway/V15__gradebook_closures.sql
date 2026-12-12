CREATE TABLE gradebook_closures (
 period_id VARCHAR(36) NOT NULL,
 classroom_id VARCHAR(36) NOT NULL,
 shift VARCHAR(20) NOT NULL,
 revision INT NOT NULL,
 closed BOOLEAN NOT NULL,
 actor VARCHAR(190) NOT NULL,
 reason VARCHAR(500) NOT NULL,
 changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(period_id,classroom_id,shift,revision),
 CONSTRAINT fk_close_period FOREIGN KEY(period_id) REFERENCES gradebook_periods(id)
);
ALTER TABLE report_cards
 ADD COLUMN final_room_id VARCHAR(36) NULL,
 ADD COLUMN final_revision INT NULL,
 ADD INDEX ix_report_closure(period_id,final_room_id,shift,final_revision);
