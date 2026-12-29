package com.groupsettle.web.aop;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Spring AOP Aspect (MCA12 Module 4) providing centralized audit logging
 * for all service-layer trip, expense, and settlement mutations.
 */
@Aspect
@Component
public class AuditLoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditLoggingAspect.class);

    @AfterReturning("execution(* com.groupsettle.web.service.TripService.*(..))")
    public void logAfterServiceSuccess(JoinPoint joinPoint) {
        log.debug("TripService executed: {}", joinPoint.getSignature().toShortString());
    }

    @AfterThrowing(pointcut = "execution(* com.groupsettle.web.service.TripService.*(..))", throwing = "ex")
    public void logAfterServiceError(JoinPoint joinPoint, Throwable ex) {
        log.warn("TripService failed in {}: {}", joinPoint.getSignature().toShortString(), ex.getMessage());
    }
}
