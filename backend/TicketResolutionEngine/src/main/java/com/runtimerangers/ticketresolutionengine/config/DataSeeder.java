package com.runtimerangers.ticketresolutionengine.config;

import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import com.runtimerangers.ticketresolutionengine.repository.TicketCategoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final TicketCategoryRepository ticketCategoryRepository;

    @Override
    public void run(String... args) {
        if (ticketCategoryRepository.count() == 0) {
            List<TicketCategory> defaults = List.of(
                    TicketCategory.builder().name("Network & Wi-Fi").description("Connectivity, VPN, and Wi-Fi issues").build(),
                    TicketCategory.builder().name("Hardware").description("Laptop, monitor, keyboard, and peripherals").build(),
                    TicketCategory.builder().name("Software & Access").description("Applications, licenses, and permissions").build(),
                    TicketCategory.builder().name("Email & Accounts").description("Corporate email, SSO, and password resets").build()
            );
            ticketCategoryRepository.saveAll(defaults);
            log.info("Seeded {} default ticket categories.", defaults.size());
        }
    }
}
