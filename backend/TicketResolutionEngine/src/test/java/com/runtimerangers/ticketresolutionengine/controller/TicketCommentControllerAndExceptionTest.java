package com.runtimerangers.ticketresolutionengine.controller;

import com.runtimerangers.ticketresolutionengine.config.CustomUserDetails;
import com.runtimerangers.ticketresolutionengine.config.CustomUserDetailsService;
import com.runtimerangers.ticketresolutionengine.config.SecurityConfig;
import com.runtimerangers.ticketresolutionengine.dto.response.CommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.DeleteCommentResponse;
import com.runtimerangers.ticketresolutionengine.dto.response.TicketCommentsResponse;
import com.runtimerangers.ticketresolutionengine.entity.User;
import com.runtimerangers.ticketresolutionengine.enums.Role;
import com.runtimerangers.ticketresolutionengine.exception.*;
import com.runtimerangers.ticketresolutionengine.filters.JwtAuthenticationFilter;
import com.runtimerangers.ticketresolutionengine.filters.JwtService;
import com.runtimerangers.ticketresolutionengine.service.TicketCommentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = TicketCommentController.class)
@Import({
        SecurityConfig.class,
        JwtAuthenticationFilter.class,
        JwtService.class,
        CustomAuthenticationEntryPoint.class,
        CustomAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class TicketCommentControllerAndExceptionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private TicketCommentService ticketCommentService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    private String employeeToken;

    @BeforeEach
    void setUp() {
        User employee = User.builder()
                .id(1L)
                .username("ankit_kumar")
                .email("ankit@company.com")
                .password("encoded")
                .role(Role.USER)
                .enabled(true)
                .build();
        CustomUserDetails userDetails = new CustomUserDetails(employee);
        when(customUserDetailsService.loadUserByUsername("ankit@company.com")).thenReturn(userDetails);
        employeeToken = jwtService.generateToken(userDetails);
    }

    @Test
    void getComments_withoutJwt_shouldReturn401StandardErrorResponse() throws Exception {
        mockMvc.perform(get("/api/tickets/100/comments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/tickets/100/comments"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void addComment_validJwtAndBody_shouldReturn201() throws Exception {
        CommentResponse response = CommentResponse.builder()
                .id(1L)
                .ticketId(100L)
                .authorId(1L)
                .authorUsername("ankit_kumar")
                .authorRole("USER")
                .content("The Wi-Fi issue is still occurring.")
                .canEdit(true)
                .canDelete(true)
                .canReply(true)
                .createdAt(LocalDateTime.now())
                .build();

        when(ticketCommentService.addComment(eq(100L), any(), eq("ankit@company.com"))).thenReturn(response);

        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"The Wi-Fi issue is still occurring.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.content").value("The Wi-Fi issue is still occurring."))
                .andExpect(jsonPath("$.authorUsername").value("ankit_kumar"));
    }

    @Test
    void addComment_emptyContent_shouldReturn400WithValidationDetails() throws Exception {
        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Request validation failed"))
                .andExpect(jsonPath("$.details.content").value("Comment cannot be empty"))
                .andExpect(jsonPath("$.path").value("/api/tickets/100/comments"));
    }

    @Test
    void addComment_exceedingMaxLength_shouldReturn400WithValidationDetails() throws Exception {
        String tooLong = "x".repeat(2001);
        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details.content").value("Comment cannot exceed 2000 characters"));
    }

    @Test
    void getComments_negativeTicketId_shouldTriggerConstraintViolation400() throws Exception {
        mockMvc.perform(get("/api/tickets/-5/comments")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details").exists());
    }

    @Test
    void addComment_malformedJson_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void getComments_unauthorizedOperation_shouldReturn403() throws Exception {
        when(ticketCommentService.getTicketComments(eq(100L), eq("ankit@company.com"), anyInt(), anyInt()))
                .thenThrow(new UnauthorizedOperationException("You are not authorized to access this ticket's discussion"));

        mockMvc.perform(get("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void getComment_nonexistentResource_shouldReturn404() throws Exception {
        when(ticketCommentService.getCommentById(100L, 999L, "ankit@company.com"))
                .thenThrow(new ResourceNotFoundException("Comment", "id", 999L));

        mockMvc.perform(get("/api/tickets/100/comments/999")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void replyToComment_crossTicketParent_shouldReturn422() throws Exception {
        when(ticketCommentService.replyToComment(eq(100L), eq(20L), any(), eq("ankit@company.com")))
                .thenThrow(new InvalidTicketOperationException("Parent comment does not belong to ticket 100"));

        mockMvc.perform(post("/api/tickets/100/comments/20/replies")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Reply text\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.error").value("UNPROCESSABLE_ENTITY"));
    }

    @Test
    void unsupportedMethodAndMediaType_shouldReturn405And415() throws Exception {
        mockMvc.perform(patch("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("METHOD_NOT_ALLOWED"));

        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("plain text"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.error").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void badRequestAndDuplicateResource_shouldReturn400And409() throws Exception {
        when(ticketCommentService.addComment(eq(100L), any(), eq("ankit@company.com")))
                .thenThrow(new BadRequestException("Comment cannot be empty"))
                .thenThrow(new DuplicateResourceException("Duplicate comment submission"));

        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Valid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Comment cannot be empty"));

        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Valid\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Duplicate comment submission"));
    }

    @Test
    void dataIntegrityAndGeneralException_shouldReturn409And500WithoutStackTrace() throws Exception {
        when(ticketCommentService.addComment(eq(100L), any(), eq("ankit@company.com")))
                .thenThrow(new DataIntegrityViolationException("SQL constraint fk_xyz"));

        mockMvc.perform(post("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Valid content\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Request conflicts with existing data or database constraints"));

        when(ticketCommentService.getTicketComments(eq(100L), eq("ankit@company.com"), anyInt(), anyInt()))
                .thenThrow(new RuntimeException("Simulated internal DB password failure"));

        mockMvc.perform(get("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected internal error occurred. Please try again later."));
    }

    @Test
    void getUpdateDeleteComments_happyPathEndpoints_shouldReturn200() throws Exception {
        TicketCommentsResponse listResponse = TicketCommentsResponse.builder()
                .ticketId(100L)
                .totalComments(1)
                .page(0)
                .size(20)
                .totalTopLevelComments(1)
                .totalPages(1)
                .comments(List.of(CommentResponse.builder()
                        .id(1L)
                        .ticketId(100L)
                        .authorUsername("ankit_kumar")
                        .authorRole("USER")
                        .content("Hello")
                        .build()))
                .build();

        when(ticketCommentService.getTicketComments(100L, "ankit@company.com", 0, 20))
                .thenReturn(listResponse);
        when(ticketCommentService.updateComment(eq(100L), eq(1L), any(), eq("ankit@company.com")))
                .thenReturn(CommentResponse.builder().id(1L).content("Edited").edited(true).build());
        when(ticketCommentService.deleteComment(100L, 1L, "ankit@company.com"))
                .thenReturn(DeleteCommentResponse.builder().id(1L).ticketId(100L).deleted(true).message("Comment deleted successfully").build());

        mockMvc.perform(get("/api/tickets/100/comments")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalComments").value(1));

        mockMvc.perform(put("/api/tickets/100/comments/1")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Edited\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.edited").value(true));

        mockMvc.perform(delete("/api/tickets/100/comments/1")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(true));
    }
}
