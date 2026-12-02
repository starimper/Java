package spring.sis1.shared.aop;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import spring.sis1.course.app.CourseService;
import spring.sis1.shared.NotFoundException;
import spring.sis1.support.InMemoryCourseRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the aspect on a hand-built proxy (no Spring context): the real CourseService is wrapped
 * by the aspect exactly as Spring would do it, then the log output is inspected.
 */
class ServiceLoggingAspectTest {

    private final Logger aspectLogger = (Logger) LoggerFactory.getLogger(ServiceLoggingAspect.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private InMemoryCourseRepository repository;
    private CourseService proxy;

    @BeforeEach
    void setUp() {
        logs.start();
        aspectLogger.addAppender(logs);
        aspectLogger.setLevel(Level.DEBUG);

        repository = new InMemoryCourseRepository();
        AspectJProxyFactory factory = new AspectJProxyFactory(new CourseService(repository));
        factory.setProxyTargetClass(true);                 // CourseService is a class, so CGLIB, as in Boot
        factory.addAspect(new ServiceLoggingAspect());
        proxy = factory.getProxy();
    }

    @AfterEach
    void tearDown() {
        aspectLogger.detachAppender(logs);
        aspectLogger.setLevel(null);
    }

    @Test
    void returnsTheResultUnchangedAndLogsSignatureAndTime() {
        long id = repository.add("INFT3132", 5, 25, 0);

        assertEquals("INFT3132", proxy.findById(id).getCode());

        assertEquals(2, logs.list.size());
        assertEquals(Level.DEBUG, logs.list.get(0).getLevel());
        String done = logs.list.get(1).getFormattedMessage();
        assertEquals(Level.INFO, logs.list.get(1).getLevel());
        assertTrue(done.contains("CourseService.findById(..)"), done);
        assertTrue(done.contains("ok in "), done);
        assertTrue(done.contains(" ms"), done);
    }

    @Test
    void rethrowsTheSameExceptionAndStillLogsTheTime() {
        NotFoundException thrown = assertThrows(NotFoundException.class, () -> proxy.findById(999));

        assertEquals("Course 999 not found", thrown.getMessage());
        String done = logs.list.get(logs.list.size() - 1).getFormattedMessage();
        assertTrue(done.contains("failed with NotFoundException"), done);
        assertTrue(done.contains(" ms"), done);
    }

    @Test
    void logsOnlyTheSignature() {
        long id = repository.add("INFT3132", 5, 25, 0);

        proxy.findById(id);

        assertEquals("-> CourseService.findById(..)", logs.list.get(0).getFormattedMessage());
        assertTrue(logs.list.get(1).getFormattedMessage()
                .matches("<- CourseService\\.findById\\(\\.\\.\\) ok in \\d+ ms"),
                logs.list.get(1).getFormattedMessage());
    }
}
