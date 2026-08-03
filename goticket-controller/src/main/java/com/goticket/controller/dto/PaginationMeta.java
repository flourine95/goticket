package com.goticket.controller.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.data.domain.Page;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PaginationMeta(
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious,
        boolean first,
        boolean last
) {

    public static PaginationMeta from(Page<?> page) {
        int pageNumber = page.getNumber() + 1;
        return new PaginationMeta(
                pageNumber,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext(),
                page.hasPrevious(),
                page.isFirst(),
                page.isLast()
        );
    }

    public static PaginationMeta of(int page, int size, long totalElements) {
        int totalPages = (size > 0) ? (int) Math.ceil((double) totalElements / size) : 0;
        return new PaginationMeta(
                page,
                size,
                totalElements,
                totalPages,
                page < totalPages,
                page > 1,
                page <= 1,
                page >= totalPages
        );
    }
}
