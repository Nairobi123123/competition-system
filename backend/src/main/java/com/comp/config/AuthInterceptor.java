package com.comp.config;

import com.comp.common.JwtUtil;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper om = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;
        String token = req.getHeader("Authorization");
        if (StringUtils.hasText(token) && token.startsWith("Bearer ")) {
            token = token.substring(7);
            try {
                Claims c = jwtUtil.parse(token);
                UserContext.set(new UserContext.LoginUser(
                        Long.valueOf(c.getSubject()),
                        c.get("username", String.class),
                        null,
                        c.get("userType", String.class),
                        null
                ));
                return true;
            } catch (Exception e) {
                resp.setStatus(401);
                resp.setContentType("application/json;charset=utf-8");
                resp.getWriter().write(om.writeValueAsString(Result.fail(401, "登录已过期，请重新登录")));
                return false;
            }
        }
        resp.setStatus(401);
        resp.setContentType("application/json;charset=utf-8");
        resp.getWriter().write(om.writeValueAsString(Result.fail(401, "未登录")));
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) {
        UserContext.clear();
    }
}
