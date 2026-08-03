package com.goticket.controller;

import com.goticket.application.service.OrderService;
import com.goticket.application.service.TicketDetailCacheService;
import com.goticket.controller.dto.ApiResponse;
import com.goticket.domain.dto.TicketDetailCache;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketDetailCacheService ticketDetailCacheService;
    private final OrderService orderService;

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TicketDetailCache>> getTicketDetail(
            @PathVariable("id") Long id,
            @RequestParam(value = "version", required = false) Long versionUser) {
        TicketDetailCache detail = ticketDetailCacheService.getTicketDetail(id, versionUser);
        if (detail == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error("TICKET_NOT_FOUND", "Ticket not found with id: " + id));
        }
        return ResponseEntity.ok(ApiResponse.success("TICKET_DETAIL_SUCCESS", "Get ticket details successfully", detail));
    }

    @PostMapping("/{id}/warm-up")
    public ResponseEntity<ApiResponse<Map<String, Object>>> warmUpStock(
            @PathVariable("id") Long id,
            @RequestParam(value = "stock", defaultValue = "1000") int stock) {
        orderService.warmUpStock(id, stock);
        return ResponseEntity.ok(ApiResponse.success(
                "TICKET_WARMUP_SUCCESS",
                "Stock warmed up successfully",
                Map.of("ticketId", id, "stock", stock)
        ));
    }
}
