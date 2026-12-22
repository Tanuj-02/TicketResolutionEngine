package com.runtimerangers.incident.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.runtimerangers.incident.entity.ApplicationService;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.entity.IncidentActivity;
import com.runtimerangers.incident.enums.ActivityType;
import com.runtimerangers.incident.enums.IncidentSeverity;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:incident_timeline_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
class IncidentActivityRepositoryJpaTest {

    @Autowired
    private ApplicationServiceRepository serviceRepository;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private IncidentActivityRepository activityRepository;

    @Test
    void filtersByIncidentIdPaginatesAndUsesDeterministicTieBreaker() {
        ApplicationService svc = serviceRepository.saveAndFlush(
                new ApplicationService("Checkout API", "prod", "Checkout service"));
        Incident target = incidentRepository.saveAndFlush(
                new Incident("INC-TL-1", "Outage", "Payment failed", svc, IncidentSeverity.P1, 101L));
        Incident other = incidentRepository.saveAndFlush(
                new Incident("INC-TL-2", "Slow", "High latency", svc, IncidentSeverity.P3, 101L));

        Instant t1 = Instant.parse("2026-12-22T10:00:00Z");
        Instant t2 = Instant.parse("2026-12-22T10:05:00Z");

        IncidentActivity a1 = activityWithTime(target, 101L, ActivityType.CREATED, "Created", t1);
        IncidentActivity a2 = activityWithTime(target, 102L, ActivityType.ASSIGNED, "Assigned", t2);
        IncidentActivity a3 = activityWithTime(target, 102L, ActivityType.ACKNOWLEDGED, "Acknowledged", t2);
        activityRepository.save(a1);
        activityRepository.save(a2);
        activityRepository.save(a3);
        activityRepository.save(activityWithTime(other, 101L, ActivityType.CREATED, "Other incident", t2));
        activityRepository.flush();

        Sort sort = Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"));
        Page<IncidentActivity> page0 = activityRepository.findByIncident_Id(target.getId(), PageRequest.of(0, 2, sort));
        Page<IncidentActivity> page1 = activityRepository.findByIncident_Id(target.getId(), PageRequest.of(1, 2, sort));
        Page<IncidentActivity> empty = activityRepository.findByIncident_Id(9999L, PageRequest.of(0, 10, sort));

        assertThat(page0.getTotalElements()).isEqualTo(3);
        assertThat(page0.getTotalPages()).isEqualTo(2);
        assertThat(page0.getContent()).extracting(IncidentActivity::getType)
                .containsExactly(ActivityType.ACKNOWLEDGED, ActivityType.ASSIGNED);
        assertThat(page1.getContent()).extracting(IncidentActivity::getType)
                .containsExactly(ActivityType.CREATED);
        assertThat(empty.getContent()).isEmpty();
        assertThat(empty.getTotalElements()).isZero();
    }

    private IncidentActivity activityWithTime(
            Incident incident, Long actorId, ActivityType type, String message, Instant occurredAt) {
        IncidentActivity activity = new IncidentActivity(incident, actorId, type, message);
        ReflectionTestUtils.setField(activity, "occurredAt", occurredAt);
        return activity;
    }
}
