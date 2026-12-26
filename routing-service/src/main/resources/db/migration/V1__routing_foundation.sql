CREATE TABLE skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL UNIQUE
);
CREATE TABLE category_skills (
    category_id BIGINT PRIMARY KEY,
    skill_id BIGINT NOT NULL,
    FOREIGN KEY (skill_id) REFERENCES skills(id)
);
CREATE TABLE agent_skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    agent_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    UNIQUE (agent_id, skill_id),
    FOREIGN KEY (skill_id) REFERENCES skills(id)
);
CREATE TABLE agent_shifts (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    agent_id BIGINT NOT NULL,
    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,
    CHECK (ends_at > starts_at),
    INDEX (agent_id, starts_at)
);
CREATE TABLE agent_capacities (
    agent_id BIGINT PRIMARY KEY,
    max_active INT NOT NULL CHECK (max_active >= 0)
);
CREATE TABLE routing_attempts (
    event_id VARCHAR(36) PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    selected_agent_id BIGINT,
    decided_at DATETIME(6) NOT NULL,
    CHECK ((outcome = 'SELECTED' AND selected_agent_id IS NOT NULL)
        OR (outcome <> 'SELECTED' AND selected_agent_id IS NULL)),
    INDEX (ticket_id)
);
