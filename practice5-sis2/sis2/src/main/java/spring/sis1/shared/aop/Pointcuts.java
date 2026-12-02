package spring.sis1.shared.aop;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;

@Aspect
public class Pointcuts {


    @Pointcut("execution(public * spring.sis1..app.*Service.*(..))")
    public void serviceLayer() {
    }
}
