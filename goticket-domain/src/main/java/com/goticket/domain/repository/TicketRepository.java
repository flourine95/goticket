package com.goticket.domain.repository;

import com.goticket.domain.model.Ticket;

import java.util.Optional;

public interface TicketRepository {
    Optional<Ticket> findById(Long id);
    Ticket save(Ticket ticket);
}
