package com.runtimerangers.ticketresolutionengine.dto.response;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketCommentsResponse {

    private Long ticketId;

    private long totalComments;

    private int page;

    private int size;

    private long totalTopLevelComments;

    private int totalPages;

    private List<CommentResponse> comments;
}
