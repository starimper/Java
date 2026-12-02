package spring.sis3.shared.aop;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;

@Aspect
public class Pointcuts {

    @Pointcut("execution(public * spring.sis3..app.*Service.*(..))")
    public void serviceLayer() {
    }
}
