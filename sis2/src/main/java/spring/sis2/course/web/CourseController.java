package spring.sis2.course.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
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
import spring.sis2.course.app.CourseService;
import spring.sis2.course.domain.Course;
import spring.sis2.course.web.dto.CourseResponse;
import spring.sis2.course.web.dto.CreateCourseRequest;
import spring.sis2.enrollment.app.EnrollmentService;
import spring.sis2.enrollment.web.EnrollmentApiMapper;
import spring.sis2.enrollment.web.dto.EnrollmentResponse;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/courses")
public class CourseController {

    private final CourseService courses;
    private final EnrollmentService enrollments;
    private final CourseApiMapper courseMapper;
    private final EnrollmentApiMapper enrollmentMapper;

    public CourseController(CourseService courses, EnrollmentService enrollments,
                            CourseApiMapper courseMapper, EnrollmentApiMapper enrollmentMapper) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.courseMapper = courseMapper;
        this.enrollmentMapper = enrollmentMapper;
    }

    @GetMapping
    public PagedModel<CourseResponse> list(@RequestParam(required = false) Integer minCredits,
                                            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return courseMapper.toPagedModel(
                courses.list(minCredits, courseMapper.toPageQuery(pageable)), pageable);
    }

    @GetMapping("/{id}")
    public CourseResponse get(@PathVariable @Positive long id) {
        return courseMapper.toResponse(courses.findById(id));
    }

    @GetMapping("/{id}/enrollments")
    public List<EnrollmentResponse> listEnrollments(@PathVariable @Positive long id) {
        return enrollments.listActiveByCourse(id).stream()
                .map(enrollmentMapper::toResponse)
                .toList();
    }

    @PostMapping
    public ResponseEntity<CourseResponse> create(@Valid @RequestBody CreateCourseRequest request,
                                                  UriComponentsBuilder uri) {
        Course created = courses.create(courseMapper.toCommand(request));
        URI location = uri.path("/api/v1/courses/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(courseMapper.toResponse(created));
    }
}
