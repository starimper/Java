package spring.sis1.shared.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import spring.sis1.course.app.CourseService;
import spring.sis1.course.domain.Course;
import spring.sis1.enrollment.app.EnrollStudentCommand;
import spring.sis1.enrollment.app.EnrollmentService;
import spring.sis1.enrollment.domain.EnrollmentStatus;
import spring.sis1.shared.NotFoundException;
import spring.sis1.shared.aop.ServiceLoggingAspect;
import spring.sis1.support.InMemoryCourseRepository;
import spring.sis1.support.InMemoryEnrollmentRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Small Spring context (no web, no database): the real CacheConfig, the real services and the
 * logging aspect on top of in-memory repositories. A counting repository shows when the "database"
 * is really hit.
 */
@SpringJUnitConfig(CourseCachingTest.TestBeans.class)
class CourseCachingTest {

    @Configuration
    @EnableAspectJAutoProxy
    @Import({CacheConfig.class, CourseService.class, EnrollmentService.class, ServiceLoggingAspect.class})
    static class TestBeans {
        @Bean
        CountingCourseRepository courseRepository() {
            return new CountingCourseRepository();
        }

        @Bean
        InMemoryEnrollmentRepository enrollmentRepository() {
            return new InMemoryEnrollmentRepository();
        }

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2025-01-01T10:00:00Z"), ZoneOffset.UTC);
        }
    }

    /** The in-memory adapter plus a counter of findById calls (= "queries to the database"). */
    static class CountingCourseRepository extends InMemoryCourseRepository {
        final AtomicInteger findByIdCalls = new AtomicInteger();

        @Override
        public Optional<Course> findById(long id) {
            findByIdCalls.incrementAndGet();
            return super.findById(id);
        }
    }

    @Autowired CourseService courseService;
    @Autowired EnrollmentService enrollmentService;
    @Autowired CountingCourseRepository courses;
    @Autowired CacheManager cacheManager;

    private long courseId;

    @BeforeEach
    void setUp() {
        cacheManager.getCache(CacheConfig.COURSES).clear();
        courseId = courses.add("INFT3132", 5, 25, 0);
        courses.findByIdCalls.set(0);
    }

    @Test
    void secondReadOfTheSameCourseComesFromTheCache() {
        Course first = courseService.findById(courseId);
        Course second = courseService.findById(courseId);

        assertSame(first, second);
        assertEquals(1, courses.findByIdCalls.get());
    }

    @Test
    void differentIdsAreCachedSeparately() {
        long other = courses.add("INFT4501", 3, 2, 0);
        courses.findByIdCalls.set(0);

        courseService.findById(courseId);
        courseService.findById(other);
        courseService.findById(courseId);

        assertEquals(2, courses.findByIdCalls.get());
    }

    @Test
    void aMissingCourseIsNotCached() {
        assertThrows(NotFoundException.class, () -> courseService.findById(999));
        assertThrows(NotFoundException.class, () -> courseService.findById(999));

        assertEquals(2, courses.findByIdCalls.get());
        assertNull(cacheManager.getCache(CacheConfig.COURSES).get(999L));
    }

    @Test
    void enrollingEvictsTheCourseSoTheNextReadSeesTheNewSeatCount() {
        assertEquals(0, courseService.findById(courseId).getEnrolledCount());   // now cached

        enrollmentService.enroll(new EnrollStudentCommand(1L, courseId));

        assertNull(cacheManager.getCache(CacheConfig.COURSES).get(courseId));
        assertEquals(1, courseService.findById(courseId).getEnrolledCount());
    }

    @Test
    void cancellingEvictsTheCourse() {
        long enrollmentId = enrollmentService.enroll(new EnrollStudentCommand(1L, courseId)).getId();
        assertEquals(1, courseService.findById(courseId).getEnrolledCount());   // cached with 1 seat taken

        enrollmentService.cancel(enrollmentId);

        assertEquals(0, courseService.findById(courseId).getEnrolledCount());
    }

    @Test
    void changingTheStatusEvictsTheCourse() {
        long enrollmentId = enrollmentService.enroll(new EnrollStudentCommand(1L, courseId)).getId();
        assertEquals(1, courseService.findById(courseId).getEnrolledCount());

        enrollmentService.updateStatus(enrollmentId, EnrollmentStatus.CANCELLED);

        assertEquals(0, courseService.findById(courseId).getEnrolledCount());
    }
}
