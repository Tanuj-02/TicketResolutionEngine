package com.runtimerangers.incident.entity;

import jakarta.persistence.*;
import lombok.Getter;

@Getter
@Entity
@Table(name = "application_services")
public class ApplicationService {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private String environment;

    private String description;

    private boolean active;

    protected ApplicationService() {}
    public ApplicationService(String name, String environment, String description) {
        this.name = name;
        this.environment = environment;
        this.description = description;
        this.active = true;
    }

    public void updateDetails(
            String name,
            String environment,
            String description
    ) {
        this.name = name;
        this.environment = environment;
        this.description = description;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }
}
