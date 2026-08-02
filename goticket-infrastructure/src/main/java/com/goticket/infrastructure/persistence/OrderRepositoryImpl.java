package com.goticket.infrastructure.persistence;

import com.goticket.domain.model.Order;
import com.goticket.domain.repository.OrderRepository;
import com.goticket.infrastructure.persistence.entity.OrderEntity;
import com.goticket.infrastructure.persistence.repository.OrderJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class OrderRepositoryImpl implements OrderRepository {

    private final OrderJpaRepository orderJpaRepository;

    @Override
    public Order save(Order order) {
        if (order == null) {
            return null;
        }
        OrderEntity entity = toEntity(order);
        OrderEntity saved = orderJpaRepository.save(entity);
        return toDomain(saved);
    }

    @Override
    public Optional<Order> findById(Long id) {
        return orderJpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<Order> findByUserId(Long userId) {
        return orderJpaRepository.findByUserId(userId).stream()
                .map(this::toDomain)
                .toList();
    }

    private Order toDomain(OrderEntity entity) {
        if (entity == null) return null;
        return Order.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .ticketId(entity.getTicketId())
                .quantity(entity.getQuantity())
                .totalPrice(entity.getTotalPrice())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private OrderEntity toEntity(Order order) {
        if (order == null) return null;
        return OrderEntity.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .ticketId(order.getTicketId())
                .quantity(order.getQuantity())
                .totalPrice(order.getTotalPrice())
                .status(order.getStatus())
                .createdAt(order.getCreatedAt())
                .build();
    }
}
