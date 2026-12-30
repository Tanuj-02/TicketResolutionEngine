package com.runtimerangers.ticketresolutionengine.dto.request;

import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import jakarta.validation.constraints.NotNull;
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
public class CategoryRequest {

    @jakarta.validation.constraints.NotBlank
    @jakarta.validation.constraints.Size(max = 100)
    private String name;
    @jakarta.validation.constraints.Size(max = 500)
    private String description;
    @NotNull(message = "Required skill is mandatory")
    private AgentSkill requiredSkill;
}
