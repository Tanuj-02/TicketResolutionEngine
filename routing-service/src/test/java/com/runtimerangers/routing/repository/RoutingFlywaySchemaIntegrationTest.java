package com.runtimerangers.routing.repository;

import com.runtimerangers.routing.entity.AgentCapacity;
import com.runtimerangers.routing.entity.AgentShift;
import com.runtimerangers.routing.entity.AgentSkill;
import com.runtimerangers.routing.entity.CategorySkill;
import com.runtimerangers.routing.entity.Skill;
import com.runtimerangers.routing.entity.RoutingAttempt;
import com.runtimerangers.routing.entity.RoutingOutcome;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(FlywayAutoConfiguration.class)
@ActiveProfiles("test")
class RoutingFlywaySchemaIntegrationTest {

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private CategorySkillRepository categorySkillRepository;

    @Autowired
    private AgentSkillRepository agentSkillRepository;

    @Autowired
    private AgentShiftRepository agentShiftRepository;

    @Autowired
    private AgentCapacityRepository agentCapacityRepository;

    @Autowired
    private RoutingAttemptRepository routingAttemptRepository;

    @Test
    void routingDecisionRetainsSelectedCapacityForReplay() {
        RoutingAttempt attempt = new RoutingAttempt();
        attempt.setEventId("5d785029-d6d4-4b6a-a715-0c7ecaed4b4c");
        attempt.setTicketId(42L);
        attempt.setOutcome(RoutingOutcome.SELECTED);
        attempt.setSelectedAgentId(7L);
        attempt.setSelectedCapacity(3);
        attempt.setDecidedAt(Instant.parse("2026-12-31T10:00:00Z"));

        routingAttemptRepository.saveAndFlush(attempt);

        assertThat(routingAttemptRepository.findById(attempt.getEventId()))
                .get()
                .extracting(RoutingAttempt::getSelectedCapacity)
                .isEqualTo(3);
    }

    @Test
    void flywayMigrationsAndJpaEntities_persistAndQueryAcrossAllRoutingTables() {
        Skill javaSkill = new Skill();
        javaSkill.setName("Java");
        javaSkill.setDescription("Spring Boot & JVM");
        javaSkill.setActive(true);
        javaSkill = skillRepository.save(javaSkill);

        Skill networkSkill = new Skill();
        networkSkill.setName("Network");
        networkSkill.setDescription("VPN & DNS");
        networkSkill.setActive(false);
        networkSkill = skillRepository.save(networkSkill);

        assertThat(skillRepository.existsByNameIgnoreCase("java")).isTrue();
        assertThat(skillRepository.findByActiveOrderByNameAsc(true))
                .extracting(Skill::getName)
                .containsExactly("Java");

        CategorySkill categorySkill = new CategorySkill();
        categorySkill.setCategoryId(101L);
        categorySkill.setSkillId(javaSkill.getId());
        categorySkillRepository.save(categorySkill);
        assertThat(categorySkillRepository.findById(101L))
                .get()
                .extracting(CategorySkill::getSkillId)
                .isEqualTo(javaSkill.getId());

        AgentSkill firstAgentSkill = new AgentSkill();
        firstAgentSkill.setAgentId(42L);
        firstAgentSkill.setSkillId(javaSkill.getId());
        agentSkillRepository.save(firstAgentSkill);
        assertThat(agentSkillRepository.findByAgentId(42L)).hasSize(1);

        agentSkillRepository.deleteAllByAgentId(42L);
        assertThat(agentSkillRepository.findByAgentId(42L)).isEmpty();

        AgentShift afternoonShift = new AgentShift();
        afternoonShift.setAgentId(42L);
        afternoonShift.setStartsAt(Instant.parse("2026-12-28T13:00:00Z"));
        afternoonShift.setEndsAt(Instant.parse("2026-12-28T17:00:00Z"));

        AgentShift morningShift = new AgentShift();
        morningShift.setAgentId(42L);
        morningShift.setStartsAt(Instant.parse("2026-12-28T09:00:00Z"));
        morningShift.setEndsAt(Instant.parse("2026-12-28T12:00:00Z"));

        agentShiftRepository.saveAll(List.of(afternoonShift, morningShift));
        List<AgentShift> orderedShifts = agentShiftRepository.findByAgentIdOrderByStartsAtAsc(42L);
        assertThat(orderedShifts).hasSize(2);
        assertThat(orderedShifts.get(0).getStartsAt()).isEqualTo(Instant.parse("2026-12-28T09:00:00Z"));
        assertThat(orderedShifts.get(1).getStartsAt()).isEqualTo(Instant.parse("2026-12-28T13:00:00Z"));

        AgentCapacity capacity = new AgentCapacity();
        capacity.setAgentId(42L);
        capacity.setMaxActive(6);
        agentCapacityRepository.save(capacity);
        assertThat(agentCapacityRepository.findById(42L))
                .get()
                .extracting(AgentCapacity::getMaxActive)
                .isEqualTo(6);
    }
}
