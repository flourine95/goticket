package com.goticket.domain.dto;

import com.goticket.domain.model.Ticket;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketDetailCache implements Serializable {
    private Ticket ticket;
    private Long version;
    private Instant cacheTime;
}
