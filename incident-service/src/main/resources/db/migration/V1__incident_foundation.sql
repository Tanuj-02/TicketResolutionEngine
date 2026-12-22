CREATE TABLE application_services (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 name VARCHAR(120) NOT NULL,
 environment VARCHAR(40) NOT NULL,
 description VARCHAR(500),
 active BOOLEAN NOT NULL,
 UNIQUE (name, environment)
);
CREATE TABLE incidents (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 code VARCHAR(64) NOT NULL UNIQUE,
 title VARCHAR(150) NOT NULL,
 description TEXT NOT NULL,
 application_service_id BIGINT NOT NULL,
 severity VARCHAR(16) NOT NULL,
 status VARCHAR(24) NOT NULL,
 created_by_user_id BIGINT NOT NULL,
 assigned_responder_id BIGINT,
 resolution TEXT,
 created_at DATETIME(6) NOT NULL,
 acknowledged_at DATETIME(6),
 resolved_at DATETIME(6),
 closed_at DATETIME(6),
 version BIGINT NOT NULL,
 FOREIGN KEY (application_service_id) REFERENCES application_services(id),
 INDEX (assigned_responder_id, status)
);
CREATE TABLE incident_activities (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 incident_id BIGINT NOT NULL,
 actor_user_id BIGINT NOT NULL,
 type VARCHAR(32) NOT NULL,
 message VARCHAR(1000) NOT NULL,
 occurred_at DATETIME(6) NOT NULL,
 FOREIGN KEY (incident_id) REFERENCES incidents(id),
 INDEX (incident_id, occurred_at, id)
);
