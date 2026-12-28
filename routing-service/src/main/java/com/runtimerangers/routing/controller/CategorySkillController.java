package com.runtimerangers.routing.controller;

import com.runtimerangers.routing.dto.request.CategorySkillRequest;
import com.runtimerangers.routing.dto.response.CategorySkillResponse;
import com.runtimerangers.routing.service.CategorySkillService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/routing/categories")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Category Skill Mappings", description = "Admin APIs to map ticket categories to required routing skills")
@SecurityRequirement(name = "bearerAuth")
public class CategorySkillController {

    private final CategorySkillService categorySkillService;

    @GetMapping
    @Operation(summary = "List all category-to-skill mappings (ADMIN)")
    public ResponseEntity<List<CategorySkillResponse>> listAll() {
        return ResponseEntity.ok(categorySkillService.listAll());
    }

    @GetMapping("/{categoryId}/skill")
    @Operation(summary = "Get required skill mapping for a category (ADMIN)")
    public ResponseEntity<CategorySkillResponse> getMapping(
            @PathVariable @Positive(message = "Category ID must be positive") Long categoryId
    ) {
        return ResponseEntity.ok(categorySkillService.getByCategoryId(categoryId));
    }

    @PutMapping("/{categoryId}/skill")
    @Operation(summary = "Create or replace required skill mapping for a category (ADMIN)")
    public ResponseEntity<CategorySkillResponse> saveOrUpdateMapping(
            @PathVariable @Positive(message = "Category ID must be positive") Long categoryId,
            @Valid @RequestBody CategorySkillRequest request
    ) {
        return ResponseEntity.ok(categorySkillService.saveOrUpdate(categoryId, request));
    }
}
