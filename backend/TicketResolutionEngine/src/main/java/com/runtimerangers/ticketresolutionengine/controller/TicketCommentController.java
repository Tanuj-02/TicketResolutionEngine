package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.dto.request.CreateCommentRequest;
import com.runtimerangers.ticketresolutionengine.dto.request.UpdateCommentRequest;
import com.runtimerangers.ticketresolutionengine.dto.response.CommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.DeleteCommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.ErrorResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketCommentsResponse;
import com.runtimerangers.ticketresolutionengine.service.TicketCommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequestMapping("/api/tickets/{ticketId}/comments")
@RequiredArgsConstructor
@Tag(name = "Ticket Comments", description = "Nested discussion comments and moderation endpoints for tickets")
@SecurityRequirement(name = "bearerAuth")
public class TicketCommentController {

    private final TicketCommentService ticketCommentService;

    @PostMapping
    @Operation(summary = "Add a top-level comment to a ticket")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Comment created"),
            @ApiResponse(responseCode = "400", description = "Validation failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ticket not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<CommentResponse> addComment(
            @PathVariable @Positive(message = "Ticket ID must be positive") Long ticketId,
            @Valid @RequestBody CreateCommentRequest request,
            Authentication authentication
    ) {
        CommentResponse response = ticketCommentService.addComment(ticketId, request, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{commentId}/replies")
    @Operation(summary = "Reply to an existing comment on a ticket")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Reply created"),
            @ApiResponse(responseCode = "400", description = "Validation failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ticket or parent comment not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Invalid parent-ticket relationship or deleted parent",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<CommentResponse> replyToComment(
            @PathVariable @Positive(message = "Ticket ID must be positive") Long ticketId,
            @PathVariable @Positive(message = "Comment ID must be positive") Long commentId,
            @Valid @RequestBody CreateCommentRequest request,
            Authentication authentication
    ) {
        CommentResponse response = ticketCommentService.replyToComment(
                ticketId, commentId, request, authentication.getName()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Retrieve nested comments and replies for a ticket")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Comments retrieved"),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ticket not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<TicketCommentsResponse> getTicketComments(
            @PathVariable @Positive(message = "Ticket ID must be positive") Long ticketId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page index must be 0 or greater") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "Page size must be at least 1")
            @Max(value = 100, message = "Page size cannot exceed 100") int size,
            Authentication authentication
    ) {
        TicketCommentsResponse response = ticketCommentService.getTicketComments(
                ticketId, authentication.getName(), page, size
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{commentId}")
    @Operation(summary = "Retrieve a specific comment on a ticket")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Comment retrieved"),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ticket or comment not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<CommentResponse> getCommentById(
            @PathVariable @Positive(message = "Ticket ID must be positive") Long ticketId,
            @PathVariable @Positive(message = "Comment ID must be positive") Long commentId,
            Authentication authentication
    ) {
        CommentResponse response = ticketCommentService.getCommentById(
                ticketId, commentId, authentication.getName()
        );
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{commentId}")
    @Operation(summary = "Edit an existing comment")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Comment updated"),
            @ApiResponse(responseCode = "400", description = "Validation failed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ticket or comment not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Comment is deleted",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<CommentResponse> updateComment(
            @PathVariable @Positive(message = "Ticket ID must be positive") Long ticketId,
            @PathVariable @Positive(message = "Comment ID must be positive") Long commentId,
            @Valid @RequestBody UpdateCommentRequest request,
            Authentication authentication
    ) {
        CommentResponse response = ticketCommentService.updateComment(
                ticketId, commentId, request, authentication.getName()
        );
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{commentId}")
    @Operation(summary = "Soft-delete a comment")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Comment deleted"),
            @ApiResponse(responseCode = "401", description = "Unauthorized",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Forbidden",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Ticket or comment not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "422", description = "Comment is already deleted",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<DeleteCommentResponse> deleteComment(
            @PathVariable @Positive(message = "Ticket ID must be positive") Long ticketId,
            @PathVariable @Positive(message = "Comment ID must be positive") Long commentId,
            Authentication authentication
    ) {
        DeleteCommentResponse response = ticketCommentService.deleteComment(
                ticketId, commentId, authentication.getName()
        );
        return ResponseEntity.ok(response);
    }
}
