package spring.sis1.shared.paging;

import java.util.List;

/**
 * "Which page do I want, in which order": a framework-free replacement for Spring's Pageable,
 * so the application and domain layers never import Spring Data.
 */
public record PageQuery(int page, int size, List<Order> orders) {

    public PageQuery {
        if (page < 0) {
            throw new IllegalArgumentException("page must not be negative");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size must be at least 1");
        }
        orders = List.copyOf(orders);
    }

    public record Order(String property, boolean ascending) {
    }
}
