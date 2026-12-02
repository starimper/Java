package spring.sis2.enrollment.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import spring.sis2.enrollment.app.EnrollmentService;
import spring.sis2.enrollment.domain.Enrollment;
import spring.sis2.enrollment.web.dto.CreateEnrollmentRequest;
import spring.sis2.enrollment.web.dto.EnrollmentResponse;
import spring.sis2.enrollment.web.dto.UpdateEnrollmentStatusRequest;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollments;
    private final EnrollmentApiMapper mapper;

    public EnrollmentController(EnrollmentService enrollments, EnrollmentApiMapper mapper) {
        this.enrollments = enrollments;
        this.mapper = mapper;
    }

    @GetMapping("/{id}")
    public EnrollmentResponse get(@PathVariable @Positive long id) {
        return mapper.toResponse(enrollments.findById(id));
    }

    @PostMapping
    public ResponseEntity<EnrollmentResponse> create(@Valid @RequestBody CreateEnrollmentRequest request,
                                                       UriComponentsBuilder uri) {
        Enrollment created = enrollments.enroll(mapper.toCommand(request));
        URI location = uri.path("/api/v1/enrollments/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(mapper.toResponse(created));
    }

    @PatchMapping("/{id}")
    public EnrollmentResponse updateStatus(@PathVariable @Positive long id,
                                            @Valid @RequestBody UpdateEnrollmentStatusRequest request) {
        return mapper.toResponse(enrollments.updateStatus(id, request.status()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable @Positive long id) {
        enrollments.cancel(id);
        return ResponseEntity.noContent().build();
    }
}
