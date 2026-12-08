package com.runtimerangers.ticketresolutionengine.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommentResponse {

    private Long id;

    private Long ticketId;

    private Long parentCommentId;

    private Long authorId;

    private String authorUsername;

    private String authorRole;

    private String content;

    private boolean edited;

    private boolean deleted;

    private boolean canEdit;

    private boolean canDelete;

    private boolean canReply;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    @Builder.Default
    private List<CommentResponse> replies = new ArrayList<>();
}
