package spring.sis1.enrollment.app;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.sis1.course.domain.CourseRepository;
import spring.sis1.enrollment.domain.Enrollment;
import spring.sis1.enrollment.domain.EnrollmentConflictException;
import spring.sis1.enrollment.domain.EnrollmentRepository;
import spring.sis1.enrollment.domain.EnrollmentStatus;
import spring.sis1.shared.NotFoundException;
import spring.sis1.shared.config.CacheConfig;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;


@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;
    private final Clock clock;

    public EnrollmentService(EnrollmentRepository enrollments, CourseRepository courses, Clock clock) {
        this.enrollments = enrollments;
        this.courses = courses;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Enrollment findById(long id) {
        return find(id);
    }

    @Transactional(readOnly = true)
    public List<Enrollment> listActiveByCourse(long courseId) {
        requireCourse(courseId);
        return enrollments.findActiveByCourse(courseId);
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, key = "#command.courseId()")
    @Transactional
    public Enrollment enroll(EnrollStudentCommand command) {
        requireCourse(command.courseId());
        rejectIfAlreadyEnrolled(command.studentId(), command.courseId());
        takeSeat(command.courseId());

          return enrollments.save(Enrollment.start(command.studentId(), command.courseId(), LocalDateTime.now(clock)));
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, allEntries = true)
    @Transactional
    public Enrollment updateStatus(long id, EnrollmentStatus target) {
        Enrollment enrollment = find(id);
        if (enrollment.getStatus() == target) {
            return enrollment;
        }
        if (target == EnrollmentStatus.ENROLLED) {
            rejectIfAlreadyEnrolled(enrollment.getStudentId(), enrollment.getCourseId());
            takeSeat(enrollment.getCourseId());
            enrollment.activate();
        } else {
            enrollment.cancel();
            courses.releaseSeat(enrollment.getCourseId());
        }
        return enrollments.save(enrollment);
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, allEntries = true)
    @Transactional
    public void cancel(long id) {
        Enrollment enrollment = find(id);
        enrollment.cancel();
        courses.releaseSeat(enrollment.getCourseId());
        enrollments.save(enrollment);
    }

    private Enrollment find(long id) {
        return enrollments.findById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment " + id + " not found"));
    }

    private void requireCourse(long courseId) {
        if (!courses.existsById(courseId)) {
            throw new NotFoundException("Course " + courseId + " not found");
        }
    }

    private void rejectIfAlreadyEnrolled(long studentId, long courseId) {
        enrollments.findActive(studentId, courseId).ifPresent(existing -> {
            throw new EnrollmentConflictException(
                    "Student " + studentId + " is already enrolled in course " + courseId,
                    "ALREADY_ENROLLED", existing.getId());
        });
    }

     private void takeSeat(long courseId) {
        if (!courses.reserveSeat(courseId)) {
            throw new EnrollmentConflictException(
                    "Course " + courseId + " has no free seats", "COURSE_FULL", null);
        }
    }
}
