
ALTER TABLE sla_policies
DROP CONSTRAINT CONSTRAINT_1;

ALTER TABLE sla_policies
    ADD CONSTRAINT chk_sla_policy_values
        CHECK (
            target_minutes > 0
                AND warning_lead_minutes >= 0
                AND warning_lead_minutes < target_minutes
            );