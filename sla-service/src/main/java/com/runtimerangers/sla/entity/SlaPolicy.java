package com.runtimerangers.sla.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "sla_policies")
public class SlaPolicy {

    @Id
    @Column(name = "priority", nullable = false, length = 12)
    private String priority;

    @Column(name = "target_minutes", nullable = false)
    private Integer targetMinutes;

    @Column(name = "warning_lead_minutes", nullable = false)
    private Integer warningLeadMinutes;

    public SlaPolicy(
            String priority,
            Integer targetMinutes,
            Integer warningLeadMinutes
    ) {
        this.priority = priority;
        this.targetMinutes = targetMinutes;
        this.warningLeadMinutes = warningLeadMinutes;
    }
}
