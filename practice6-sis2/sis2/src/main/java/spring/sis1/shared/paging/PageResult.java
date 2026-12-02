package spring.sis1.shared.paging;

import java.util.List;
import java.util.function.Function;

/** One page of results plus the total number of matching rows. */
public record PageResult<T>(List<T> content, long totalElements) {

    public PageResult {
        content = List.copyOf(content);
    }

    public <R> PageResult<R> map(Function<? super T, ? extends R> mapper) {
        return new PageResult<>(content.stream().<R>map(mapper).toList(), totalElements);
    }
}
