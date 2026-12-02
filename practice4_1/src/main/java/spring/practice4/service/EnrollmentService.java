package spring.practice4.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.practice4.domain.Course;
import spring.practice4.domain.Enrollment;
import spring.practice4.domain.EnrollmentStatus;
import spring.practice4.exception.EnrollmentConflictException;
import spring.practice4.exception.NotFoundException;
import spring.practice4.repository.CourseRepository;
import spring.practice4.repository.EnrollmentRepository;

import java.time.LocalDateTime;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;

    public EnrollmentService(EnrollmentRepository enrollments, CourseRepository courses) {
        this.enrollments = enrollments;
        this.courses = courses;
    }

    @Transactional(readOnly = true)
    public Enrollment findById(long id) {
        return enrollments.findById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment " + id + " not found"));
    }

    @Transactional
    public Enrollment create(long studentId, long courseId) {
        Course course = courses.findById(courseId)
                .orElseThrow(() -> new NotFoundException("Course " + courseId + " not found"));

        enrollments.findFirstByStudentIdAndCourse_IdAndStatus(studentId, courseId, EnrollmentStatus.ENROLLED)
                .ifPresent(existing -> {
                    throw new EnrollmentConflictException(
                            "Student " + studentId + " is already enrolled in course " + courseId,
                            "ALREADY_ENROLLED", existing.getId());
                });

        if (courses.reserveSeat(courseId) == 0) {
            throw new EnrollmentConflictException(
                    "Course " + courseId + " has no free seats", "COURSE_FULL", null);
        }

        Enrollment enrollment = new Enrollment(studentId, course, LocalDateTime.now(), EnrollmentStatus.ENROLLED);
        return enrollments.save(enrollment);
    }

    @Transactional
    public Enrollment updateStatus(long id, EnrollmentStatus status) {
        Enrollment existing = findManaged(id);
        EnrollmentStatus previous = existing.getStatus();

        if (status == previous) {
            return existing;
        }
        if (status == EnrollmentStatus.ENROLLED) {
            if (courses.reserveSeat(existing.getCourse().getId()) == 0) {
                throw new EnrollmentConflictException(
                        "Course " + existing.getCourse().getId() + " has no free seats", "COURSE_FULL", null);
            }
        } else if (previous == EnrollmentStatus.ENROLLED) {
            courses.releaseSeat(existing.getCourse().getId());
        }


        existing.setStatus(status);
        return existing;
    }

    @Transactional
    public void cancel(long id) {
        Enrollment existing = findManaged(id);
        if (existing.getStatus() == EnrollmentStatus.ENROLLED) {
            courses.releaseSeat(existing.getCourse().getId());
        }
        existing.setStatus(EnrollmentStatus.CANCELLED);
    }

    private Enrollment findManaged(long id) {
        return enrollments.findById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment " + id + " not found"));
    }
}
