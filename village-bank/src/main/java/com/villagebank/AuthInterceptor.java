package com.villagebank;
import jakarta.servlet.http.*;
import org.springframework.web.servlet.HandlerInterceptor;
public class AuthInterceptor implements HandlerInterceptor {
    private final UserRepo users;
    public AuthInterceptor(UserRepo users) { this.users = users; }
    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object h) throws Exception {
        if ("OPTIONS".equals(req.getMethod())) return true;
        Long uid = AuthStore.get(req.getHeader("X-Auth-Token"));
        User u = uid == null ? null : users.findById(uid).orElse(null);
        if (u == null || u.locked) {
            res.setStatus(401);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"message\":\"Please login again\"}");
            return false;
        }
        req.setAttribute("user", u);
        return true;
    }
}
