package com.runtimerangers.ticketresolutionengine.dto.response;

import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CategoryResponse {

    private Long id;
    private String name;
    private String description;
    private AgentSkill requiredSkill;

}
