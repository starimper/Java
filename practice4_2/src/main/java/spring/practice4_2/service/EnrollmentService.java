package spring.practice4_2.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.practice4_2.domain.Course;
import spring.practice4_2.domain.Enrollment;
import spring.practice4_2.domain.EnrollmentStatus;
import spring.practice4_2.exception.EnrollmentConflictException;
import spring.practice4_2.exception.NotFoundException;
import spring.practice4_2.repository.CourseRepository;
import spring.practice4_2.repository.EnrollmentRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;

    public EnrollmentService(EnrollmentRepository enrollments, CourseRepository courses) {
        this.enrollments = enrollments;
        this.courses = courses;
    }

    public Enrollment findById(long id) {
        return findWithCourse(id);
    }

    @Transactional(readOnly = true)
    public List<Enrollment> listActiveByCourse(long courseId) {
        if (!courses.existsById(courseId)) {
            throw new NotFoundException("Course " + courseId + " not found");
        }
        return enrollments.findActiveByCourse(courseId, EnrollmentStatus.ENROLLED);
    }

    @Transactional
    public Enrollment create(long studentId, long courseId) {
        Course course = courses.findById(courseId)
                .orElseThrow(() -> new NotFoundException("Course " + courseId + " not found"));

        rejectIfAlreadyEnrolled(studentId, courseId);
        takeSeat(courseId);

        Enrollment enrollment = new Enrollment(studentId, course, LocalDateTime.now(), EnrollmentStatus.ENROLLED);
        return enrollments.save(enrollment);
    }

    @Transactional
    public Enrollment updateStatus(long id, EnrollmentStatus status) {
        return changeStatus(id, status);
    }

    @Transactional
    public void cancel(long id) {
        Enrollment existing = findWithCourse(id);
        if (existing.getStatus() == EnrollmentStatus.CANCELLED) {
            throw new EnrollmentConflictException(
                    "Enrollment " + id + " is already cancelled", "ALREADY_CANCELLED", null);
        }
        changeStatus(id, EnrollmentStatus.CANCELLED);
    }
    private Enrollment changeStatus(long id, EnrollmentStatus status) {
        Enrollment existing = findWithCourse(id);
        EnrollmentStatus previous = existing.getStatus();

        if (status == previous) {
            return existing;
        }

        long courseId = existing.getCourse().getId();
        if (status == EnrollmentStatus.ENROLLED) {
            rejectIfAlreadyEnrolled(existing.getStudentId(), courseId);
            takeSeat(courseId);
        } else if (previous == EnrollmentStatus.ENROLLED) {
            courses.releaseSeat(courseId);
        }

        existing.setStatus(status);
        return existing;
    }

    private Enrollment findWithCourse(long id) {
        return enrollments.findWithCourseById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment " + id + " not found"));
    }

    private void rejectIfAlreadyEnrolled(long studentId, long courseId) {
        enrollments.findFirstByStudentIdAndCourse_IdAndStatus(studentId, courseId, EnrollmentStatus.ENROLLED)
                .ifPresent(existing -> {
                    throw new EnrollmentConflictException(
                            "Student " + studentId + " is already enrolled in course " + courseId,
                            "ALREADY_ENROLLED", existing.getId());
                });
    }

    private void takeSeat(long courseId) {
        if (courses.reserveSeat(courseId) == 0) {
            throw new EnrollmentConflictException(
                    "Course " + courseId + " has no free seats", "COURSE_FULL", null);
        }
    }
}
