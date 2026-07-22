package com.shixun.meetingroom.log;

import com.shixun.meetingroom.entity.OperationLogEntity;
import com.shixun.meetingroom.mapper.OperationLogMapper;
import com.shixun.meetingroom.security.LoginUser;
import com.shixun.meetingroom.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final OperationLogMapper operationLogMapper;

    @Around("@annotation(com.shixun.meetingroom.log.OperationLog)")
    public Object record(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();
        String resultStatus = "SUCCESS";
        String errorMessage = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable throwable) {
            resultStatus = "FAIL";
            errorMessage = throwable.getMessage();
            throw throwable;
        } finally {
            try {
                saveLog(joinPoint, resultStatus, errorMessage, (int) (System.currentTimeMillis() - start));
            } catch (Exception ignored) {
                // Operation logging must not break the main business request.
            }
        }
    }

    private void saveLog(ProceedingJoinPoint joinPoint, String resultStatus, String errorMessage, Integer costMs) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        OperationLog annotation = signature.getMethod().getAnnotation(OperationLog.class);
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        HttpServletRequest request = attributes == null ? null : attributes.getRequest();
        LoginUser user = UserContext.get();

        OperationLogEntity entity = new OperationLogEntity();
        entity.setOperatorId(user == null ? null : user.getUserId());
        entity.setOperatorName(user == null ? null : user.getRealName());
        entity.setModuleName(annotation.module());
        entity.setActionName(annotation.action());
        entity.setRequestMethod(request == null ? null : request.getMethod());
        entity.setRequestUri(request == null ? null : request.getRequestURI());
        entity.setRequestIp(request == null ? null : request.getRemoteAddr());
        entity.setResultStatus(resultStatus);
        entity.setErrorMessage(errorMessage);
        entity.setCostMs(costMs);
        operationLogMapper.insert(entity);
    }
}
