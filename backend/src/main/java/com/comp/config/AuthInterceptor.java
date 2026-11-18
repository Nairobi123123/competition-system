package com.comp.config;

import com.comp.common.JwtUtil;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompUser;
import com.comp.mapper.CompUserMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final CompUserMapper userMapper;
    private final ObjectMapper om = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;
        String token = req.getHeader("Authorization");
        if (StringUtils.hasText(token) && token.startsWith("Bearer ")) {
            token = token.substring(7);
            try {
                Claims c = jwtUtil.parse(token);
                Long userId = Long.valueOf(c.getSubject());
                CompUser user = userMapper.selectById(userId);
                if (user == null || Objects.equals(user.getStatus(), 0)) {
                    reject(resp, "账号不存在或已停用");
                    return false;
                }
                Integer tokenVersion = c.get("tokenVersion", Integer.class);
                int currentVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
                if ((tokenVersion == null ? 0 : tokenVersion) != currentVersion) {
                    reject(resp, "登录状态已失效，请重新登录");
                    return false;
                }
                UserContext.set(new UserContext.LoginUser(
                        user.getId(),
                        user.getUsername(),
                        user.getRealName(),
                        user.getUserType(),
                        user.getCollegeId(),
                        req.getRemoteAddr(),
                        Objects.equals(user.getMustChangePassword(), 1)
                ));
                if (Objects.equals(user.getMustChangePassword(), 1)
                        && !"/api/auth/change-password".equals(req.getRequestURI())
                        && !"/api/auth/me".equals(req.getRequestURI())) {
                    reject(resp, 403, "首次登录必须修改密码");
                    return false;
                }
                return true;
            } catch (Exception e) {
                reject(resp, "登录已过期，请重新登录");
                return false;
            }
        }
        reject(resp, "未登录");
        return false;
    }

    private void reject(HttpServletResponse resp, String message) throws Exception {
        reject(resp, 401, message);
    }

    private void reject(HttpServletResponse resp, int status, String message) throws Exception {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=utf-8");
        resp.getWriter().write(om.writeValueAsString(Result.fail(status, message)));
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) {
        UserContext.clear();
    }
}
