package spring.sis1.shared.aop;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;

/** Named pointcuts, so aspects refer to "serviceLayer" instead of repeating expressions. */
@Aspect
public class Pointcuts {

    /**
     * Every public method of every class named *Service in an "app" package of any feature
     * (course.app, enrollment.app, ...). Controllers and repositories are not matched.
     */
    @Pointcut("execution(public * spring.sis1..app.*Service.*(..))")
    public void serviceLayer() {
    }
}
