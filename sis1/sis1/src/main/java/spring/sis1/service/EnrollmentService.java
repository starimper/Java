package spring.sis1.service;

import spring.sis1.domain.Course;
import spring.sis1.domain.Enrollment;
import spring.sis1.domain.EnrollmentStatus;
import spring.sis1.exception.EnrollmentConflictException;
import spring.sis1.exception.NotFoundException;
import spring.sis1.repository.CourseRepository;
import spring.sis1.repository.EnrollmentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;

    public EnrollmentService(EnrollmentRepository enrollments, CourseRepository courses) {
        this.enrollments = enrollments;
        this.courses = courses;
    }

    public Enrollment findById(long id) {
        return enrollments.findById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment " + id + " not found"));
    }

    public Enrollment create(long studentId, long courseId) {
        Course course = courses.findById(courseId)
                .orElseThrow(() -> new NotFoundException("Course " + courseId + " not found"));

        enrollments.findActiveByStudentAndCourse(studentId, courseId).ifPresent(existing -> {
            throw new EnrollmentConflictException(
                    "Student " + studentId + " is already enrolled in course " + courseId,
                    "ALREADY_ENROLLED", existing.getId());
        });

        int activeCount = enrollments.findActiveByCourseId(courseId).size();
        if (activeCount >= course.getCapacity()) {
            throw new EnrollmentConflictException(
                    "Course " + courseId + " has no free seats", "COURSE_FULL", null);
        }

        Enrollment enrollment = new Enrollment(0, studentId, courseId, LocalDateTime.now(), EnrollmentStatus.ENROLLED);
        return enrollments.save(enrollment);
    }

    public Enrollment updateStatus(long id, EnrollmentStatus status) {
        Enrollment existing = findById(id);
        if (status == EnrollmentStatus.ENROLLED && existing.getStatus() != EnrollmentStatus.ENROLLED) {
            Course course = courses.findById(existing.getCourseId())
                    .orElseThrow(() -> new NotFoundException("Course " + existing.getCourseId() + " not found"));
            int activeCount = enrollments.findActiveByCourseId(existing.getCourseId()).size();
            if (activeCount >= course.getCapacity()) {
                throw new EnrollmentConflictException(
                        "Course " + existing.getCourseId() + " has no free seats", "COURSE_FULL", null);
            }
        }
        existing.setStatus(status);
        return enrollments.save(existing);
    }

    public void cancel(long id) {
        Enrollment existing = findById(id);
        existing.setStatus(EnrollmentStatus.CANCELLED);
        enrollments.save(existing);
    }
}