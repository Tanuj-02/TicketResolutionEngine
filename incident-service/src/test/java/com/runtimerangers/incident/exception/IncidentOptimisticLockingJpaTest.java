package com.runtimerangers.incident.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.runtimerangers.incident.entity.ApplicationService;
import com.runtimerangers.incident.entity.Incident;
import com.runtimerangers.incident.enums.IncidentSeverity;
import com.runtimerangers.incident.repository.ApplicationServiceRepository;
import com.runtimerangers.incident.repository.IncidentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:incident_lock_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
class IncidentOptimisticLockingJpaTest {

    @Autowired
    private ApplicationServiceRepository serviceRepository;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentUpdatesThrowOptimisticLockExceptionWithoutOverwritingLatestValue() {
        ApplicationService svc = serviceRepository.saveAndFlush(
                new ApplicationService("Auth API", "prod", "Authentication service"));
        Incident saved = incidentRepository.saveAndFlush(
                new Incident("INC-LOCK-1", "Latency spike", "High p99 latency", svc, IncidentSeverity.P2, 101L));

        EntityManager em1 = entityManagerFactory.createEntityManager();
        EntityManager em2 = entityManagerFactory.createEntityManager();

        try {
            em1.getTransaction().begin();
            em2.getTransaction().begin();

            Incident copy1 = em1.find(Incident.class, saved.getId());
            Incident copy2 = em2.find(Incident.class, saved.getId());

            copy1.changeSeverity(IncidentSeverity.P1);
            em1.getTransaction().commit();

            copy2.changeSeverity(IncidentSeverity.P3);
            assertThatThrownBy(() -> em2.getTransaction().commit())
                    .hasCauseInstanceOf(OptimisticLockException.class);
            if (em2.getTransaction().isActive()) {
                em2.getTransaction().rollback();
            }

            Incident latest = incidentRepository.findById(saved.getId()).orElseThrow();
            assertThat(latest.getSeverity()).isEqualTo(IncidentSeverity.P1);
            assertThat(latest.getVersion()).isEqualTo(1L);
        } finally {
            em1.close();
            em2.close();
        }
    }
}
