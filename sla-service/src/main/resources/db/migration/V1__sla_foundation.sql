CREATE TABLE sla_policies (
 priority VARCHAR(12) PRIMARY KEY,
 target_minutes INT NOT NULL,
 warning_lead_minutes INT NOT NULL,
 CHECK (target_minutes > warning_lead_minutes AND warning_lead_minutes > 0)
);
INSERT INTO sla_policies VALUES ('LOW',1440,120),('MEDIUM',480,60),('HIGH',120,30),('CRITICAL',30,10);

-- Resolution may arrive before creation on the separate Kafka topic.
CREATE TABLE ticket_deadlines (
 ticket_id BIGINT PRIMARY KEY,
 priority VARCHAR(12),
 created_at DATETIME(6),
 warn_at DATETIME(6),
 due_at DATETIME(6),
 resolved_at DATETIME(6),
 INDEX (resolved_at, warn_at),
 INDEX (resolved_at, due_at)
);
CREATE TABLE sla_alerts (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 ticket_id BIGINT NOT NULL,
 kind VARCHAR(12) NOT NULL,
 triggered_at DATETIME(6) NOT NULL,
 UNIQUE (ticket_id,kind),
 FOREIGN KEY (ticket_id) REFERENCES ticket_deadlines(ticket_id)
);
