package com.runtimerangers.ticketresolutionengine.dto.response;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeleteCommentResponse {

    private Long id;

    private Long ticketId;

    private boolean deleted;

    private String message;
}
