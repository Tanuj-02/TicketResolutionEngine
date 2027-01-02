package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.CategoryRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.CategoryResponse;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.repository.TicketCategoryRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "Categories")
@SecurityRequirement(name = "bearerAuth")
public class CategoryController {
    private final TicketCategoryRepository categories;

    public CategoryController(TicketCategoryRepository categories) {
        this.categories = categories;
    }

    @GetMapping
    @Operation(summary = "List ticket categories")
    public List<CategoryResponse> list() {
        return categories.findAll().stream().map(category -> new CategoryResponse(
                category.getId(), category.getName(), category.getDescription(),category.getRequiredSkill())).toList();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a ticket category (ADMIN)")
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        TicketCategory category = new TicketCategory(
                null,
                request.getName().trim(),
                request.getDescription()
        );
        category.setRequiredSkill(request.getRequiredSkill());
        category = categories.save(category);
        return ResponseEntity.status(201).body(new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getRequiredSkill()
        ));
    }
}
