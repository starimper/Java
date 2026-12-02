package spring.sis3.course.infra;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import spring.sis3.course.domain.Course;
import spring.sis3.course.domain.CourseRepository;
import spring.sis3.shared.InvalidRequestException;
import spring.sis3.shared.paging.PageQuery;
import spring.sis3.shared.paging.PageResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Adapter: implements the domain port with Spring Data JPA. */
@Repository
public class JpaCourseRepository implements CourseRepository {

    // Properties a client may sort by. Anything else is a 400, not a 500 and not a leaked column.
    private static final Set<String> SORTABLE = Set.of("id", "code", "title", "credits", "capacity", "enrolledCount");

    private final SpringDataCourseRepository jpa;
    private final CourseEntityMapper mapper;

    public JpaCourseRepository(SpringDataCourseRepository jpa, CourseEntityMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<Course> findById(long id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public boolean existsById(long id) {
        return jpa.existsById(id);
    }

    @Override
    public boolean existsByCode(String code) {
        return jpa.existsByCode(code);
    }

    @Override
    public Course save(Course course) {
        return mapper.toDomain(jpa.save(mapper.toEntity(course)));
    }

    @Override
    public PageResult<Course> findAll(Integer minCredits, PageQuery query) {
        Pageable pageable = toPageable(query);
        Page<CourseEntity> page = minCredits == null
                ? jpa.findAll(pageable)
                : jpa.findByCreditsGreaterThanEqual(minCredits, pageable);
        return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
    }

    @Override
    public boolean reserveSeat(long courseId) {
        return jpa.reserveSeat(courseId) > 0;
    }

    @Override
    public void releaseSeat(long courseId) {
        jpa.releaseSeat(courseId);
    }

    private Pageable toPageable(PageQuery query) {
        List<Sort.Order> orders = new ArrayList<>();
        boolean sortedById = false;
        for (PageQuery.Order order : query.orders()) {
            if (!SORTABLE.contains(order.property())) {
                throw new InvalidRequestException("Cannot sort by '" + order.property()
                        + "'. Allowed: " + SORTABLE.stream().sorted().toList());
            }
            sortedById |= order.property().equals("id");
            orders.add(order.ascending() ? Sort.Order.asc(order.property()) : Sort.Order.desc(order.property()));
        }
        // Sorting by a non-unique column alone gives unstable pages (rows may repeat or vanish
        // between pages). "id" as the last key makes the order total.
        if (!sortedById) {
            orders.add(Sort.Order.asc("id"));
        }
        return PageRequest.of(query.page(), query.size(), Sort.by(orders));
    }
}
