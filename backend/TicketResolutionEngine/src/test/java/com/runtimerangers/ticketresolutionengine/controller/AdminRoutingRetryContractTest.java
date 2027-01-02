package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.response.RoutingRetryResponse;
import com.runtimerangers.ticketresolutionengine.enums.AssignmentFailureReason;
import com.runtimerangers.ticketresolutionengine.enums.TicketStatus;
import com.runtimerangers.ticketresolutionengine.service.AdminService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRoutingRetryContractTest {

    @Mock
    private AdminService adminService;

    @InjectMocks
    private AdminController adminController;

    @Test
    void retryRouting_delegatesToAdminServiceAndReturnsOk() {
        UUID retryEventId = UUID.randomUUID();
        RoutingRetryResponse expected = new RoutingRetryResponse(
                42L,
                "IT-42",
                TicketStatus.OPEN,
                null,
                true,
                retryEventId,
                true,
                AssignmentFailureReason.NO_SKILL_MATCH
        );

        when(adminService.retryRouting(42L)).thenReturn(expected);

        ResponseEntity<RoutingRetryResponse> response = adminController.retryRouting(42L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(expected, response.getBody());
        verify(adminService).retryRouting(42L);
    }

    @Test
    void retryRouting_requiresAdminRoleOnServiceMethod() throws NoSuchMethodException {
        Method method = AdminService.class.getMethod("retryRouting", Long.class);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);

        assertNotNull(preAuthorize);
        assertTrue(preAuthorize.value().contains("ADMIN"));
    }
}
