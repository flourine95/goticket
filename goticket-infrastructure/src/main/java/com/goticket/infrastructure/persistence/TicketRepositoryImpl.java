package com.goticket.infrastructure.persistence;

import com.goticket.domain.model.Ticket;
import com.goticket.domain.repository.TicketRepository;
import com.goticket.infrastructure.persistence.entity.TicketEntity;
import com.goticket.infrastructure.persistence.repository.TicketJpaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TicketRepositoryImpl implements TicketRepository {

    private final TicketJpaRepository ticketJpaRepository;

    @PersistenceContext
    private final EntityManager entityManager;

    @Override
    public Optional<Ticket> findById(Long id) {
        return ticketJpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    @Transactional
    public Ticket save(Ticket ticket) {
        if (ticket.getId() != null) {
            Optional<TicketEntity> existingOpt = ticketJpaRepository.findById(ticket.getId());
            if (existingOpt.isPresent()) {
                TicketEntity existing = existingOpt.get();
                existing.setTitle(ticket.getTitle());
                existing.setPrice(ticket.getPrice());
                existing.setStock(ticket.getStock());
                existing.setStatus(ticket.getStatus());
                TicketEntity saved = ticketJpaRepository.save(existing);
                return toDomain(saved);
            } else {
                String sql = "INSERT INTO tickets (id, title, price, stock, status, version) " +
                             "VALUES (:id, :title, :price, :stock, :status, 0) " +
                             "ON CONFLICT (id) DO UPDATE SET title = EXCLUDED.title, price = EXCLUDED.price, stock = EXCLUDED.stock, status = EXCLUDED.status";
                entityManager.createNativeQuery(sql)
                        .setParameter("id", ticket.getId())
                        .setParameter("title", ticket.getTitle())
                        .setParameter("price", ticket.getPrice())
                        .setParameter("stock", ticket.getStock())
                        .setParameter("status", ticket.getStatus())
                        .executeUpdate();

                return ticketJpaRepository.findById(ticket.getId()).map(this::toDomain).orElse(null);
            }
        }

        TicketEntity entity = TicketEntity.builder()
                .title(ticket.getTitle())
                .price(ticket.getPrice())
                .stock(ticket.getStock())
                .status(ticket.getStatus())
                .version(0L)
                .build();

        TicketEntity saved = ticketJpaRepository.save(entity);
        return toDomain(saved);
    }

    private Ticket toDomain(TicketEntity entity) {
        if (entity == null) return null;
        return Ticket.builder()
                .id(entity.getId())
                .title(entity.getTitle())
                .price(entity.getPrice())
                .stock(entity.getStock())
                .status(entity.getStatus())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
