package pos.admin.dto;

import java.util.List;

public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static int clampSize(int size) {
        return Math.clamp(size, 1, 200);
    }

    public static int calcTotalPages(long totalElements, int safeSize) {
        return totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
    }

    public static int clampPage(int requestedPage, int totalPages) {
        int nonNeg = Math.max(requestedPage, 0);
        return (totalPages > 0 && nonNeg >= totalPages) ? (totalPages - 1) : nonNeg;
    }
}
