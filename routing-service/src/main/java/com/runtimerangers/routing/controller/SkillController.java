package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.dto.request.CreateSkillRequest;
import com.runtimerangers.routing.dto.request.UpdateSkillRequest;
import com.runtimerangers.routing.dto.response.SkillResponse;
import com.runtimerangers.routing.service.SkillService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/routing/skills")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Routing Skills", description = "Admin APIs to create, list, and update routing skills")
@SecurityRequirement(name = "bearerAuth")
public class SkillController {

    private final SkillService skillService;

    @PostMapping
    @Operation(summary = "Create a routing skill (ADMIN)")
    public ResponseEntity<SkillResponse> create(@Valid @RequestBody CreateSkillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skillService.create(request));
    }

    @GetMapping
    @Operation(summary = "List routing skills (ADMIN)")
    public ResponseEntity<List<SkillResponse>> list(
            @RequestParam(required = false) Boolean active
    ) {
        return ResponseEntity.ok(skillService.list(active));
    }

    @PutMapping("/{skillId}")
    @Operation(summary = "Update an existing routing skill (ADMIN)")
    public ResponseEntity<SkillResponse> update(
            @PathVariable @Positive(message = "Skill ID must be positive") Long skillId,
            @Valid @RequestBody UpdateSkillRequest request
    ) {
        return ResponseEntity.ok(skillService.update(skillId, request));
    }
}
