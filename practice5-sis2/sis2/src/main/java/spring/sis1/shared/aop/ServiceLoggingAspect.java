package spring.sis1.shared.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;


@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ServiceLoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(ServiceLoggingAspect.class);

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
