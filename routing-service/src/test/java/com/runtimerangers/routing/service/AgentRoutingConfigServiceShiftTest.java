package com.runtimerangers.routing.service;

import com.runtimerangers.routing.client.TicketBackendClient;
import com.runtimerangers.routing.dto.request.AgentShiftsRequest;
import com.runtimerangers.routing.dto.request.ShiftWindowRequest;
import com.runtimerangers.routing.dto.response.AgentShiftsResponse;
import com.runtimerangers.routing.entity.AgentShift;
import com.runtimerangers.routing.exception.BadRequestException;
import com.runtimerangers.routing.repository.AgentShiftRepository;
import com.runtimerangers.routing.repository.AgentSkillRepository;
import com.runtimerangers.routing.repository.SkillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentRoutingConfigServiceShiftTest {

    @Mock
    private AgentSkillRepository agentSkillRepository;

    @Mock
    private AgentShiftRepository agentShiftRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private TicketBackendClient ticketBackendClient;

    @InjectMocks
    private AgentRoutingConfigService service;

    @Test
    void replaceAgentShifts_validUtcWindows_savesInOrder() {
        Instant s1 = Instant.parse("2026-12-27T09:00:00Z");
        Instant e1 = Instant.parse("2026-12-27T17:00:00Z");

        when(agentShiftRepository.saveAll(anyList())).thenAnswer(inv -> {
            List<AgentShift> list = inv.getArgument(0);
            for (int i = 0; i < list.size(); i++) {
                list.get(i).setId((long) (i + 1));
            }
            return list;
        });

        AgentShiftsResponse response = service.replaceAgentShifts(
                7L,
                new AgentShiftsRequest(List.of(new ShiftWindowRequest(s1, e1)))
        );

        verify(ticketBackendClient).verifyAgent(7L);
        verify(agentShiftRepository).deleteAllByAgentId(7L);
        assertEquals(7L, response.agentId());
        assertEquals(1, response.shifts().size());
        assertEquals(s1, response.shifts().get(0).startsAt());
        assertEquals(e1, response.shifts().get(0).endsAt());
    }

    @Test
    void replaceAgentShifts_equalOrReversedTimes_throwsBadRequest() {
        Instant t1 = Instant.parse("2026-12-27T18:00:00Z");
        Instant t2 = Instant.parse("2026-12-27T09:00:00Z");

        BadRequestException reversed = assertThrows(BadRequestException.class,
                () -> service.replaceAgentShifts(7L, new AgentShiftsRequest(List.of(new ShiftWindowRequest(t1, t2)))));
        assertEquals("Invalid shift: start time must be earlier than end time.", reversed.getMessage());

        BadRequestException equal = assertThrows(BadRequestException.class,
                () -> service.replaceAgentShifts(7L, new AgentShiftsRequest(List.of(new ShiftWindowRequest(t1, t1)))));
        assertEquals("Invalid shift: start time must be earlier than end time.", equal.getMessage());

        verify(agentShiftRepository, never()).saveAll(anyList());
    }
}
