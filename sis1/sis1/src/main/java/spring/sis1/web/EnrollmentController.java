package spring.sis1.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import spring.sis1.domain.Enrollment;
import spring.sis1.service.EnrollmentService;
import spring.sis1.web.dto.CreateEnrollmentRequest;
import spring.sis1.web.dto.EnrollmentResponse;
import spring.sis1.web.dto.UpdateEnrollmentStatusRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@Validated
@RestController
@RequestMapping("/api/v1/enrollments")
public class EnrollmentController {

    private final EnrollmentService enrollments;

    public EnrollmentController(EnrollmentService enrollments) {
        this.enrollments = enrollments;
    }

    @GetMapping("/{id}")
    public EnrollmentResponse get(@PathVariable @Positive long id) {
        return EnrollmentResponse.from(enrollments.findById(id));
    }

    @PostMapping
    public ResponseEntity<EnrollmentResponse> create(@Valid @RequestBody CreateEnrollmentRequest req,
                                                     UriComponentsBuilder uri) {
        Enrollment created = enrollments.create(req.studentId(), req.courseId());
        URI location = uri.path("/api/v1/enrollments/{id}").buildAndExpand(created.getId()).toUri();
        return ResponseEntity.created(location).body(EnrollmentResponse.from(created));
    }

    @PatchMapping("/{id}")
    public EnrollmentResponse updateStatus(@PathVariable @Positive long id,
                                           @Valid @RequestBody UpdateEnrollmentStatusRequest req) {
        return EnrollmentResponse.from(enrollments.updateStatus(id, req.status()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable @Positive long id) {
        enrollments.cancel(id);
        return ResponseEntity.noContent().build();
    }
}

