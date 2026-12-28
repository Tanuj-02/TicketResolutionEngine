
-- MySQL 8 names the unnamed check in V1 after the table.
ALTER TABLE sla_policies
DROP CHECK sla_policies_chk_1;

ALTER TABLE sla_policies
    ADD CONSTRAINT chk_sla_policy_values
        CHECK (
            target_minutes > 0
                AND warning_lead_minutes >= 0
                AND warning_lead_minutes < target_minutes
            );
