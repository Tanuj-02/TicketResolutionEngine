
package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.dto.response.RoutingAttemptResponse;
import com.runtimerangers.routing.service.RoutingDiagnosticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/routing/admin/tickets")
@RequiredArgsConstructor
public class RoutingDiagnosticsController {

    private final RoutingDiagnosticsService diagnosticsService;

    @GetMapping("/{ticketId}/attempts")
    public ResponseEntity<Page<RoutingAttemptResponse>> getRoutingAttempts(
            @PathVariable Long ticketId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "decidedAt")
        );

        return ResponseEntity.ok(
                diagnosticsService.getAttemptsByTicketId(ticketId, pageable)
        );
    }
}

