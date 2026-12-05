package com.uniwork.controller;

import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.PasswordResetService;
import com.uniwork.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

/**
 * Controller xử lý xác thực, đăng nhập, đăng ký và phân quyền hệ thống UniWork
 * 
 * @author Cao Trần Duy Minh - PC11166 (Nghiệp vụ Đăng ký & Đăng nhập Hệ thống
 *         UniWork)
 */
@Controller
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final UserService userService;
    private final PasswordResetService passwordResetService;

    // Giao diện đăng nhập
    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "registered", required = false) String registered,
            @RequestParam(value = "logout", required = false) String logout,
            Model model) {
        if (registered != null) {
            model.addAttribute("success", "Đăng ký tài khoản thành công! Vui lòng đăng nhập.");
        }
        if (logout != null) {
            model.addAttribute("info", "Bạn đã đăng xuất khỏi hệ thống!");
        }
        return "login";
    }

    // Xử lý form đăng nhập (hỗ trợ cả Tên đăng nhập hoặc Email)
    @PostMapping("/login")
    public String processLogin(@RequestParam("username") String username,
            @RequestParam("password") String password,
            HttpSession session,
            Model model) {
        // Kiểm tra thông tin xác thực
        boolean isValid = userService.authenticate(username, password);
        if (!isValid) {
            Optional<User> lockedCheck = userService.findByUsernameOrEmail(username);
            if (lockedCheck.isPresent()
                    && Boolean.FALSE.equals(lockedCheck.get().getActive())
                    && password != null
                    && password.equals(lockedCheck.get().getPassword())) {
                model.addAttribute("error", "Tài khoản của bạn đã bị tạm khóa. Vui lòng liên hệ Quản trị viên!");
            } else {
                model.addAttribute("error", "Tên đăng nhập / Email hoặc mật khẩu không chính xác!");
            }
            model.addAttribute("username", username);
            return "login";
        }

        // Lấy đối tượng User đã xác thực thành công
        Optional<User> userOpt = userService.findByUsernameOrEmail(username);
        if (userOpt.isEmpty()) {
            model.addAttribute("error", "Tài khoản không tồn tại trên hệ thống!");
            return "login";
        }
        User currentUser = userOpt.get();

        // Lưu thông tin người dùng vào session
        session.setAttribute("currentUser", currentUser);
        session.setAttribute("userRole", currentUser.getRole().name());
        log.info("Người dùng '{}' đăng nhập thành công với vai trò {}", currentUser.getUsername(),
                currentUser.getRole());

        // Chuyển hướng đến URL đã lưu trước đó nếu có
        String redirectAfterLogin = (String) session.getAttribute("redirectAfterLogin");
        if (redirectAfterLogin != null && !redirectAfterLogin.isBlank()) {
            session.removeAttribute("redirectAfterLogin");
            return "redirect:" + redirectAfterLogin;
        }

        // Phân luồng mặc định theo vai trò tài khoản: Luôn đưa về trang TỔNG QUAN
        // (Dashboard)
        if (currentUser.getRole() == Role.SUPER_ADMIN) {
            return "redirect:/admin/dashboard";
        } else if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            return "redirect:/employer/dashboard";
        } else {
            // Sinh viên đăng nhập thành công sẽ được chuyển thẳng tới Sàn việc làm (/jobs)
            // để tìm việc & ứng tuyển
            return "redirect:/jobs";
        }
    }

    // Giao diện đăng ký tài khoản mới
    @GetMapping("/register")
    public String registerPage(Model model) {
        return "register";
    }

    // Xử lý gửi biểu mẫu đăng ký (tài khoản Sinh viên; Nhà tuyển dụng đăng ký riêng tại /employer/register)
    @PostMapping("/register")
    public String processRegister(@RequestParam("fullName") String fullName,
            @RequestParam("username") String username,
            @RequestParam("email") String email,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam("password") String password,
            @RequestParam("confirmPassword") String confirmPassword,
            Model model) {
        // Kiểm tra tính hợp lệ của mật khẩu xác nhận
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Mật khẩu xác nhận không trùng khớp!");
            preserveFormData(model, fullName, username, email, phone);
            return "register";
        }
        // Kiểm tra độ dài mật khẩu
        if (password.length() < 6) {
            model.addAttribute("error", "Mật khẩu phải có độ dài tối thiểu là 6 ký tự trở lên!");
            preserveFormData(model, fullName, username, email, phone);
            return "register";
        }

        // Khởi tạo đối tượng User mới với vai trò mặc định là Sinh viên
        User newUser = User.builder()
                .fullName(fullName.trim())
                .username(username.trim())
                .email(email.trim().toLowerCase())
                .phone(phone != null && !phone.isBlank() ? phone.trim() : null)
                .password(password)
                .role(Role.STUDENT)
                .active(true)
                .build();

        try {
            User savedUser = userService.registerUser(newUser);
            log.info("Đăng ký thành công tài khoản Sinh viên mới: {} ({})", savedUser.getUsername(), savedUser.getRole());
            return "redirect:/login?registered=true";
        } catch (IllegalArgumentException ex) {
            // Lỗi trùng tên đăng nhập hoặc email
            model.addAttribute("error", ex.getMessage());
            preserveFormData(model, fullName, username, email, phone);
            return "register";
        } catch (Exception ex) {
            log.error("Lỗi khi đăng ký tài khoản: ", ex);
            model.addAttribute("error", "Đã xảy ra lỗi trong quá trình tạo tài khoản. Vui lòng thử lại!");
            preserveFormData(model, fullName, username, email, phone);
            return "register";
        }
    }

    // Đăng xuất khỏi hệ thống
    @GetMapping("/logout")
    public String processLogout(HttpSession session) {
        if (session != null) {
            session.invalidate(); // Xóa sạch toàn bộ phiên đăng nhập
        }
        return "redirect:/login?logout=true";
    }

    @GetMapping("/access-denied")
    public String accessDenied() {
        return "access-denied";
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordPage(
            @RequestParam(value = "step", required = false) String step,
            @RequestParam(value = "email", required = false) String email,
            Model model) {
        boolean verifyStep = "verify".equalsIgnoreCase(step) && email != null && !email.isBlank();
        if (verifyStep) {
            String normalizedEmail = email.trim();
            model.addAttribute("step", "verify");
            model.addAttribute("email", normalizedEmail);
            model.addAttribute("remainingSeconds", passwordResetService.getRemainingOtpSeconds(normalizedEmail));
        } else {
            model.addAttribute("step", "request");
            if (email != null && !email.isBlank()) {
                model.addAttribute("email", email.trim());
            }
        }
        return "forgot-password";
    }

    @PostMapping("/forgot-password/send-otp")
    public String sendForgotPasswordOtp(
            @RequestParam("email") String email,
            RedirectAttributes redirectAttributes,
            Model model) {
        String cleanedEmail = email != null ? email.trim() : "";
        try {
            passwordResetService.sendPasswordResetOtp(cleanedEmail);
            redirectAttributes.addAttribute("step", "verify");
            redirectAttributes.addAttribute("email", cleanedEmail.toLowerCase());
            redirectAttributes.addFlashAttribute("success",
                    "Mã OTP gồm 6 chữ số đã được gửi tới email của bạn. Mã có hiệu lực trong 5 phút!");
            return "redirect:/forgot-password";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            model.addAttribute("step", "request");
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("email", cleanedEmail);
            return "forgot-password";
        } catch (Exception ex) {
            log.error("Lỗi khi gửi mã OTP đặt lại mật khẩu: ", ex);
            model.addAttribute("step", "request");
            model.addAttribute("error", "Đã xảy ra lỗi khi gửi email OTP. Vui lòng thử lại sau!");
            model.addAttribute("email", cleanedEmail);
            return "forgot-password";
        }
    }

    @PostMapping("/forgot-password/reset")
    public String resetPasswordWithOtp(
            @RequestParam("email") String email,
            @RequestParam("otp") String otp,
            @RequestParam("newPassword") String newPassword,
            @RequestParam("confirmPassword") String confirmPassword,
            RedirectAttributes redirectAttributes,
            Model model) {
        String cleanedEmail = email != null ? email.trim().toLowerCase() : "";
        String cleanedOtp = otp != null ? otp.trim() : "";

        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            populateVerifyModelOnError(model, cleanedEmail, cleanedOtp,
                    "Mật khẩu mới và xác nhận mật khẩu không trùng khớp!");
            return "forgot-password";
        }
        if (newPassword.length() < 6) {
            populateVerifyModelOnError(model, cleanedEmail, cleanedOtp,
                    "Mật khẩu mới phải có độ dài tối thiểu là 6 ký tự trở lên!");
            return "forgot-password";
        }

        try {
            passwordResetService.verifyOtpAndResetPassword(cleanedEmail, cleanedOtp, newPassword);
            log.info("Đặt lại mật khẩu qua OTP thành công cho email={}", cleanedEmail);
            redirectAttributes.addFlashAttribute("success",
                    "Đặt lại mật khẩu thành công! Vui lòng đăng nhập bằng mật khẩu mới.");
            return "redirect:/login";
        } catch (IllegalArgumentException ex) {
            populateVerifyModelOnError(model, cleanedEmail, cleanedOtp, ex.getMessage());
            return "forgot-password";
        } catch (Exception ex) {
            log.error("Lỗi khi xác nhận OTP đặt lại mật khẩu: ", ex);
            populateVerifyModelOnError(model, cleanedEmail, cleanedOtp,
                    "Đã xảy ra lỗi khi đặt lại mật khẩu. Vui lòng thử lại!");
            return "forgot-password";
        }
    }

    private void populateVerifyModelOnError(Model model, String email, String otp, String errorMessage) {
        model.addAttribute("step", "verify");
        model.addAttribute("email", email);
        model.addAttribute("otp", otp);
        model.addAttribute("remainingSeconds", passwordResetService.getRemainingOtpSeconds(email));
        model.addAttribute("error", errorMessage);
    }

    // Giữ lại dữ liệu người dùng đã nhập khi biểu mẫu phát sinh lỗi
    private void preserveFormData(Model model, String fullName, String username, String email, String phone) {
        model.addAttribute("fullName", fullName);
        model.addAttribute("username", username);
        model.addAttribute("email", email);
        model.addAttribute("phone", phone);
    }
}
