package spring.sis1.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import spring.sis1.domain.Course;
import spring.sis1.repository.EnrollmentRepository;
import spring.sis1.service.CourseService;
import spring.sis1.web.dto.CourseResponse;
import spring.sis1.web.dto.CreateCourseRequest;
import spring.sis1.web.dto.EnrollmentResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;

@Validated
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
    public List<CourseResponse> list(@RequestParam(required = false) Integer minCredits) {
        return courses.list(minCredits).stream()
                .map(c -> CourseResponse.from(c, enrollments.findActiveByCourseId(c.getId()).size()))
                .toList();
    }

    @GetMapping("/{id}")
    public CourseResponse get(@PathVariable @Positive long id) {
        Course course = courses.findById(id);
        return CourseResponse.from(course, enrollments.findActiveByCourseId(id).size());
    }

    @GetMapping("/{id}/enrollments")
    public List<EnrollmentResponse> listEnrollments(@PathVariable @Positive long id) {
        courses.findById(id); // 404 if the course itself doesn't exist
        return enrollments.findActiveByCourseId(id).stream().map(EnrollmentResponse::from).toList();
    }

    @PostMapping
    public ResponseEntity<CourseResponse> create(@Valid @RequestBody CreateCourseRequest req,
                                                 UriComponentsBuilder uri) {
        Course created = courses.create(new Course(0, req.code(), req.title(), req.credits(), req.capacity()));
        URI location = uri.path("/api/v1/courses/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(CourseResponse.from(created, 0));
    }
}

