package spring.sis1.shared.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Logging + execution time for the service layer (Practice 5).
 *
 * <p>One {@code @Around} advice: logs the call, measures it with {@code System.nanoTime()}
 * (monotonic, unlike currentTimeMillis), and logs the outcome in a {@code finally} block so the
 * time is reported on success and on failure alike. The result is returned and any exception is
 * rethrown unchanged, so callers (and @RestControllerAdvice) see exactly what they saw before.
 *
 * <p>{@code HIGHEST_PRECEDENCE} makes this the outermost advice, so the measured time includes
 * the transaction (begin, commit) and the cache lookup.
 *
 * <p>Arguments are never logged: they may hold student ids. Only the short signature,
 * for example {@code EnrollmentService.enroll(..)}.
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ServiceLoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(ServiceLoggingAspect.class);

    /** Calls slower than this are logged at WARN so they stand out. */
    static final long SLOW_MS = 500;

    @Around("spring.sis1.shared.aop.Pointcuts.serviceLayer()")
    public Object logAndTime(ProceedingJoinPoint pjp) throws Throwable {
        String method = pjp.getSignature().toShortString();
        log.debug("-> {}", method);
        long start = System.nanoTime();
        String outcome = "ok";
        try {
            return pjp.proceed();
        } catch (Throwable ex) {
            outcome = "failed with " + ex.getClass().getSimpleName();
            throw ex;
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            if (ms >= SLOW_MS) {
                log.warn("<- {} {} in {} ms (slow)", method, outcome, ms);
            } else {
                log.info("<- {} {} in {} ms", method, outcome, ms);
            }
        }
    }
}
