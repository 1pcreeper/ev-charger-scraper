package project.domain.aspect;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import project.domain.filter.RequestLoggingFilter;

@Aspect
@Component
@Slf4j
@ConditionalOnProperty(prefix = "service.logging", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ServiceLoggingAspect {
    @Around("execution(public * project.domain.service.common..*(..)) "
            + "|| execution(public * project.domain.service.auth..*(..))")
    public Object logServiceCall(ProceedingJoinPoint joinPoint) throws Throwable {
        String method = joinPoint.getSignature().toShortString();
        String requestId = MDC.get(RequestLoggingFilter.REQUEST_ID_MDC_KEY);
        long startedAt = System.nanoTime();
        log.debug("service.start requestId={} method={}", requestId, method);
        try {
            Object result = joinPoint.proceed();
            log.debug("service.complete requestId={} method={} outcome=success durationMs={}",
                    requestId, method, durationMillis(startedAt));
            return result;
        } catch (Throwable exception) {
            log.warn("service.complete requestId={} method={} outcome=failure durationMs={} errorType={}",
                    requestId, method, durationMillis(startedAt), exception.getClass().getSimpleName());
            throw exception;
        }
    }

    private long durationMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }
}
