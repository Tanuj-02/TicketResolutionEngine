package com.runtimerangers.sla.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SessionController {
    public record SlaSession(long userId, String role) {}

    @GetMapping("/api/sla/session")
    public SlaSession session(@AuthenticationPrincipal Jwt jwt) {
        return new SlaSession(((Number) jwt.getClaim("userId")).longValue(), jwt.getClaimAsString("role"));
    }
}
