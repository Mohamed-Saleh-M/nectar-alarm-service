package com.nectar.alarm.common;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.function.Function;

/**
 * Standard paginated envelope capped at {@value #MAX_PAGE_SIZE} items per page.
 */
public record PagedResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 10;

    public static Pageable toPageable(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize);
    }

    public static <E, D> PagedResponse<D> from(Page<E> page, Function<E, D> mapper) {
        return new PagedResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast());
    }

    public static <T> PagedResponse<T> slice(List<T> allItems, int page, int size) {
        Pageable pageable = toPageable(page, size);
        int pageNum = pageable.getPageNumber();
        int pageSize = pageable.getPageSize();
        long total = allItems.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / pageSize);
        int fromIdx = Math.min(pageNum * pageSize, allItems.size());
        int toIdx = Math.min(fromIdx + pageSize, allItems.size());
        List<T> slice = allItems.subList(fromIdx, toIdx);
        return new PagedResponse<>(
                slice,
                pageNum,
                pageSize,
                total,
                totalPages,
                pageNum == 0,
                totalPages == 0 || pageNum >= totalPages - 1);
    }
}
