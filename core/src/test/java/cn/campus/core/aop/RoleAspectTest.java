package cn.campus.core.aop;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import cn.campus.core.util.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public class RoleAspectTest {

    @RequireRole(Role.ADMIN)
    static class AdminOnly {}

    private JwtUtil jwt;
    private RoleAspect aspect;
    private RequireRole rule;

    @BeforeEach
    public void setUp() {
        jwt = mock(JwtUtil.class);
        aspect = new RoleAspect(jwt);
        rule = AdminOnly.class.getAnnotation(RequireRole.class);
    }

    @AfterEach
    public void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void bindRequest(String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (authorization != null) request.addHeader("Authorization", authorization);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @Test
    public void checkAdminAllowedTest() {
        bindRequest("Bearer admin");
        when(jwt.verifyBearer("Bearer admin")).thenReturn(new Identity(1L, Role.ADMIN));
        assertDoesNotThrow(() -> aspect.checkMethod(rule));
        assertDoesNotThrow(() -> aspect.checkClass(rule));
    }

    @Test
    public void checkStudentForbiddenTest() {
        bindRequest("Bearer student");
        when(jwt.verifyBearer("Bearer student")).thenReturn(new Identity(2L, Role.STUDENT));
        BusinessException ex = assertThrows(BusinessException.class, () -> aspect.checkMethod(rule));
        assertEquals(Reason.FORBIDDEN, ex.reason);
    }

    @Test
    public void checkInvalidTokenTest() {
        bindRequest(null);
        when(jwt.verifyBearer(null)).thenThrow(new BusinessException(Reason.UNAUTHENTICATED));
        BusinessException ex = assertThrows(BusinessException.class, () -> aspect.checkClass(rule));
        assertEquals(Reason.UNAUTHENTICATED, ex.reason);
    }
}
