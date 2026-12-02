package spring.practice4.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import spring.practice4.domain.Course;
import spring.practice4.repository.EnrollmentRepository;
import spring.practice4.service.CourseService;
import spring.practice4.web.dto.CourseResponse;
import spring.practice4.web.dto.CreateCourseRequest;
import spring.practice4.web.dto.EnrollmentResponse;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courses;
    private final EnrollmentRepository enrollments;

    public CourseController(CourseService courses, EnrollmentRepository enrollments) {
        this.courses = courses;
        this.enrollments = enrollments;
    }

    @GetMapping
    public PagedModel<CourseResponse> list(@RequestParam(required = false) Integer minCredits,
                                            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        Page<Course> page = courses.list(minCredits, pageable);
        return new PagedModel<>(page.map(CourseResponse::from));
    }

    @GetMapping("/{id}")
    public CourseResponse get(@PathVariable @Positive long id) {
        return CourseResponse.from(courses.findById(id));
    }

    @GetMapping("/{id}/enrollments")
    public List<EnrollmentResponse> listEnrollments(@PathVariable @Positive long id) {
        courses.findById(id); // 404 if the course itself doesn't exist
        return enrollments.findActiveByCourse(id, spring.practice4.domain.EnrollmentStatus.ENROLLED).stream()
                .map(EnrollmentResponse::from)
                .toList();
    }

    @PostMapping
    public ResponseEntity<CourseResponse> create(@Valid @RequestBody CreateCourseRequest req,
                                                  UriComponentsBuilder uri) {
        Course created = courses.create(req.code(), req.title(), req.credits(), req.capacity());
        URI location = uri.path("/api/v1/courses/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(CourseResponse.from(created));
    }
}
