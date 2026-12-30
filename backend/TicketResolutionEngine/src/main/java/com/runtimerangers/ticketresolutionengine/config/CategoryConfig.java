package com.runtimerangers.ticketresolutionengine.config;

import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.enums.AgentSkill;
import com.runtimerangers.ticketresolutionengine.repository.TicketCategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CategoryConfig {
    @Bean
    CommandLineRunner addOtherCategory(TicketCategoryRepository categories) {
        return args -> {
            if (categories.findByNameIgnoreCase("Other").isEmpty()) {
                TicketCategory category = new TicketCategory(
                        null,
                        "Other",
                        "An issue that does not fit an existing category. Describe it in the ticket."
                );

                if (category.getRequiredSkill() == null) {
                    category.setRequiredSkill(AgentSkill.GENERAL);
                    categories.save(category);
                }
            }
        };
    }
}
