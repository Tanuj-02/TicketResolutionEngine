ALTER TABLE ticket_deadlines
    ADD COLUMN target_minutes INT NULL,
ADD COLUMN warning_lead_minutes INT NULL;