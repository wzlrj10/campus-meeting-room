package com.shixun.meetingroom.security;

import com.shixun.meetingroom.exception.BusinessException;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

@Aspect
@Component
public class RequireRoleAspect {

    @Before("@within(com.shixun.meetingroom.security.RequireRole) || @annotation(com.shixun.meetingroom.security.RequireRole)")
    public void checkRole(JoinPoint joinPoint) {
        RequireRole requireRole = findAnnotation(joinPoint);
        if (requireRole == null) {
            return;
        }
        LoginUser user = UserContext.get();
        if (user == null) {
            throw new BusinessException(401, "请先登录");
        }
        boolean allowed = Arrays.asList(requireRole.value()).contains(user.getRoleCode());
        if (!allowed) {
            throw new BusinessException(403, "无权限访问该功能");
        }
    }

    private RequireRole findAnnotation(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RequireRole annotation = method.getAnnotation(RequireRole.class);
        if (annotation != null) {
            return annotation;
        }
        return joinPoint.getTarget().getClass().getAnnotation(RequireRole.class);
    }
}
