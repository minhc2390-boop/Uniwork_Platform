package com.uniwork.interceptor;

import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

//Bộ lọc kiểm tra phiên đăng nhập của người dùng
//author-Cao Trần-Duy-Minh-PC11166

@Component
@Slf4j
public class AuthInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest request,
            HttpServletResponse response,
            Object handler)
            throws Exception {
        String contextPath = request.getContextPath();
        String path = request.getRequestURI().substring(contextPath.length());

        // bỏ qua đường dẫn đăng ký nhà tuyển dụng công khai
        if ("/employer/register".equals(path)) {
            return true;
        }
        HttpSession session = request.getSession();
        User currentUser = (User) session.getAttribute("currentUser");

        // chưa đăng nhập => lưu URL định vào rồi đẩy về login
        if (currentUser == null) {
            log.warn("Truy cập chưa đăng nhập vào URI: {} -> Chuyển hướng về /login", path);
            session.setAttribute("redirectAfterLogin", request.getRequestURI());
            response.sendRedirect(contextPath + "/login");
            return false;
        }

        // đã đăng nhập -> kiểm tra đúng vai trò theo vùng URL

        Role role = currentUser.getRole();

        if (path.startsWith("/admin") && role != Role.SUPER_ADMIN) {
            log.warn("User '{}' (role={}) cố truy cập khu Super Admin: {}", currentUser.getUsername(), role, path);
            response.sendRedirect(contextPath + "/access-denied");
            return false;
        }
        ;

        if (path.startsWith("/employer")
                && role != Role.COMPANY_ADMIN
                && role != Role.SUPER_ADMIN) {
            log.warn("User '{}' (role={}) cố truy cập khu Nhà tuyển dụng: {}", currentUser.getUsername(), role, path);
            response.sendRedirect(contextPath + "/access-denied");
            return false;
        }
        return true;
    }
}