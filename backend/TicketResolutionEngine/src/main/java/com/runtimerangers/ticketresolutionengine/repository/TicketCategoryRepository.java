package com.runtimerangers.ticketresolutionengine.repository;
import java.util.Optional;
import com.runtimerangers.ticketresolutionengine.entity.TicketCategory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory,Long> {
    Optional<TicketCategory> findByNameIgnoreCase(String name);
}
