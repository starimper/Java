package spring.sis1.enrollment.app;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import spring.sis1.course.domain.CourseRepository;
import spring.sis1.enrollment.domain.Enrollment;
import spring.sis1.enrollment.domain.EnrollmentConflictException;
import spring.sis1.enrollment.domain.EnrollmentRepository;
import spring.sis1.enrollment.domain.EnrollmentStatus;
import spring.sis1.enrollment.domain.StudentEnrolled;
import spring.sis1.shared.NotFoundException;
import spring.sis1.shared.config.CacheConfig;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Application service: load, call the domain, save. The status rules are in Enrollment; what stays
 * here is what needs more than one object: the seat counter of the course and the "one active
 * enrollment per student and course" check.
 */
@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public EnrollmentService(EnrollmentRepository enrollments, CourseRepository courses, Clock clock,
                             ApplicationEventPublisher events) {
        this.enrollments = enrollments;
        this.courses = courses;
        this.clock = clock;
        this.events = events;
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

    // Writes that change a course's enrolledCount must evict the cached course (see CourseService.findById).
    @CacheEvict(cacheNames = CacheConfig.COURSES, key = "#command.courseId()")
    @Transactional
    public Enrollment enroll(EnrollStudentCommand command) {
        requireCourse(command.courseId());
        rejectIfAlreadyEnrolled(command.studentId(), command.courseId());
        takeSeat(command.courseId());

        // If the INSERT fails (for example on the unique index, when a concurrent duplicate got
        // there first) the whole transaction rolls back, the seat included.
        Enrollment saved = enrollments.save(
                Enrollment.start(command.studentId(), command.courseId(), LocalDateTime.now(clock)));
        publishEnrolled(saved);
        return saved;
    }

    // The course id is only known after loading the enrollment, so the whole (small) cache is cleared.
    @CacheEvict(cacheNames = CacheConfig.COURSES, allEntries = true)
    @Transactional
    public Enrollment updateStatus(long id, EnrollmentStatus target) {
        Enrollment enrollment = find(id);
        if (enrollment.getStatus() == target) {
            return enrollment;
        }
        if (target == EnrollmentStatus.ENROLLED) {
            // Re-enrolling is a new active enrollment, so the same checks as enroll() apply.
            rejectIfAlreadyEnrolled(enrollment.getStudentId(), enrollment.getCourseId());
            takeSeat(enrollment.getCourseId());
            enrollment.activate();
        } else {
            enrollment.cancel();
            courses.releaseSeat(enrollment.getCourseId());
        }
        Enrollment saved = enrollments.save(enrollment);
        if (target == EnrollmentStatus.ENROLLED) {
            publishEnrolled(saved);              // re-enrolling is a student being enrolled again
        }
        return saved;
    }

    @CacheEvict(cacheNames = CacheConfig.COURSES, allEntries = true)
    @Transactional
    public void cancel(long id) {
        Enrollment enrollment = find(id);
        enrollment.cancel();                       // throws ALREADY_CANCELLED on a second call
        courses.releaseSeat(enrollment.getCourseId());
        enrollments.save(enrollment);
    }

    // An in-process Spring event, published inside the transaction. OutboxRecorder (infra) stores it in the outbox table
    // in the same transaction, and OutboxRelay sends it to Kafka after the commit: a rolled-back enrollment never
    // produces an event, and a committed one is never lost.
    private void publishEnrolled(Enrollment enrollment) {
        events.publishEvent(StudentEnrolled.of(enrollment.getId(), enrollment.getStudentId(),
                enrollment.getCourseId(), clock.instant()));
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

    // Atomic: the UPDATE behind reserveSeat re-checks capacity inside the database, so two
    // concurrent requests cannot both take the last seat. false means the course is full.
    private void takeSeat(long courseId) {
        if (!courses.reserveSeat(courseId)) {
            throw new EnrollmentConflictException(
                    "Course " + courseId + " has no free seats", "COURSE_FULL", null);
        }
    }
}
