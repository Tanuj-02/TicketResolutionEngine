package com.runtimerangers.ticketresolutionengine.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegisterResponseDto {
    private String message;
    private Long userId;
    private String username;
    private String email;
    private String role;
}
