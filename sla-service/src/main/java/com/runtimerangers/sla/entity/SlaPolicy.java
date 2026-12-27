package com.runtimerangers.sla.entity;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Getter
@Table(name = "sla_policies")
public class SlaPolicy {
    @Id
    private String priority;

    private Integer targetMinutes;

    private Integer warningLeadMinutes;
}
