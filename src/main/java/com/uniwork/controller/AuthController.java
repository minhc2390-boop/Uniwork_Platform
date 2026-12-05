package com.uniwork.controller;

import com.uniwork.dto.EmployerRegisterDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Controller xử lý xác thực, đăng nhập, đăng ký (Sinh viên & Doanh nghiệp) và phân quyền hệ thống UniWork
 * @author Cao Trần Duy Minh - PC11166 (Nghiệp vụ Đăng ký & Đăng nhập Hệ thống UniWork)
 */
@Controller
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final UserService userService;
    private final EmployerService employerService;
    private final JobCategoryService jobCategoryService;

    // Giao diện đăng nhập
    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "registered", required = false) String registered,
            @RequestParam(value = "employerRegistered", required = false) String employerRegistered,
            @RequestParam(value = "logout", required = false) String logout,
            Model model) {
        if (registered != null) {
            model.addAttribute("success", "Đăng ký tài khoản thành công! Vui lòng đăng nhập.");
        }
        if (employerRegistered != null) {
            model.addAttribute("success", "Đăng ký tài khoản doanh nghiệp thành công! Hồ sơ công ty đang chờ quản trị viên phê duyệt (PENDING). Vui lòng đăng nhập.");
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
            model.addAttribute("error", "Tên đăng nhập / Email hoặc mật khẩu không chính xác!");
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

        // Phân luồng mặc định theo vai trò tài khoản: Luôn đưa về trang TỔNG QUAN (Dashboard)
        if (currentUser.getRole() == Role.SUPER_ADMIN) {
            return "redirect:/admin/dashboard";
        } else if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            return "redirect:/employer/dashboard";
        } else {
            // Sinh viên đăng nhập thành công sẽ được chuyển thẳng tới Sàn việc làm (/jobs) để tìm việc & ứng tuyển
            return "redirect:/jobs";
        }
    }

    // Giao diện đăng ký tài khoản mới
    @GetMapping("/register")
    public String registerPage(Model model) {
        return "register";
    }

    // Xử lý gửi biểu mẫu đăng ký
    @PostMapping("/register")
    public String processRegister(@RequestParam("fullName") String fullName,
            @RequestParam("username") String username,
            @RequestParam("email") String email,
            @RequestParam(value = "phone", required = false) String phone,
            @RequestParam("password") String password,
            @RequestParam("confirmPassword") String confirmPassword,
            @RequestParam(value = "role", defaultValue = "STUDENT") String roleStr,
            Model model) {
        // Kiểm tra tính hợp lệ của mật khẩu xác nhận
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "Mật khẩu xác nhận không trùng khớp!");
            preserveFormData(model, fullName, username, email, phone, roleStr);
            return "register";
        }
        // Kiểm tra độ dài mật khẩu
        if (password.length() < 6) {
            model.addAttribute("error", "Mật khẩu phải có độ dài tối thiểu là 6 ký tự trở lên!");
            preserveFormData(model, fullName, username, email, phone, roleStr);
            return "register";
        }

        // Xác định vai trò tài khoản đăng ký
        Role userRole = Role.STUDENT;
        if ("COMPANY_ADMIN".equalsIgnoreCase(roleStr) || "employer".equalsIgnoreCase(roleStr)) {
            userRole = Role.COMPANY_ADMIN;
        }

        // Khởi tạo đối tượng User mới
        User newUser = User.builder()
                .fullName(fullName.trim())
                .username(username.trim())
                .email(email.trim().toLowerCase())
                .phone(phone != null && !phone.isBlank() ? phone.trim() : null)
                .password(password)
                .role(userRole)
                .active(true)
                .build();

        try {
            User savedUser = userService.registerUser(newUser);

            // Tự động khởi tạo trước hồ sơ doanh nghiệp nếu đăng ký vai trò Nhà tuyển dụng
            if (savedUser.getRole() == Role.COMPANY_ADMIN) {
                try {
                    employerService.getOrCreateEmployerForUser(savedUser);
                } catch (Exception ex) {
                    log.warn("Không thể tự động tạo hồ sơ Doanh nghiệp cho '{}': {}", savedUser.getUsername(), ex.getMessage());
                }
            }

            log.info("Đăng ký thành công tài khoản mới: {} ({})", savedUser.getUsername(), savedUser.getRole());
            return "redirect:/login?registered=true";
        } catch (IllegalArgumentException ex) {
            // Lỗi trùng tên đăng nhập hoặc email
            model.addAttribute("error", ex.getMessage());
            preserveFormData(model, fullName, username, email, phone, roleStr);
            return "register";
        } catch (Exception ex) {
            log.error("Lỗi khi đăng ký tài khoản: ", ex);
            model.addAttribute("error", "Đã xảy ra lỗi trong quá trình tạo tài khoản. Vui lòng thử lại!");
            preserveFormData(model, fullName, username, email, phone, roleStr);
            return "register";
        }
    }

    // Giao diện đăng ký tài khoản Nhà tuyển dụng (Cổng Doanh nghiệp 3 phần)
    @GetMapping("/employer/register")
    public String employerRegisterPage(Model model) {
        model.addAttribute("form", new EmployerRegisterDTO());
        populateEmployerRegisterMetadata(model);
        return "employer/register";
    }

    // Xử lý đăng ký tài khoản Nhà tuyển dụng (dùng DTO + @Transactional ở EmployerService)
    @PostMapping("/employer/register")
    public String processEmployerRegister(@ModelAttribute("form") EmployerRegisterDTO form,
                                          @RequestParam(value = "logoFile", required = false) MultipartFile logoFile,
                                          Model model) {
        String validationError = validateEmployerForm(form);
        if (validationError != null) {
            model.addAttribute("error", validationError);
            populateEmployerRegisterMetadata(model);
            return "employer/register";
        }

        // Xử lý upload logo công ty (tùy chọn)
        String resolvedLogoUrl;
        try {
            resolvedLogoUrl = saveLogoFileIfPresent(logoFile, form.getCompanyLogo());
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            populateEmployerRegisterMetadata(model);
            return "employer/register";
        }

        try {
            Employer savedEmployer = employerService.registerEmployerAccount(form, resolvedLogoUrl);
            log.info("Đăng ký Nhà tuyển dụng thành công: {} - Công ty: {} (PENDING)",
                    form.getUsername(), savedEmployer.getCompanyName());
            return "redirect:/login?employerRegistered=true";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            populateEmployerRegisterMetadata(model);
            return "employer/register";
        } catch (Exception ex) {
            log.error("Lỗi khi đăng ký tài khoản doanh nghiệp: ", ex);
            model.addAttribute("error", "Đã xảy ra lỗi trong quá trình đăng ký doanh nghiệp. Vui lòng thử lại!");
            populateEmployerRegisterMetadata(model);
            return "employer/register";
        }
    }

    // Đăng xuất khỏi hệ thống
    @GetMapping("/logout")
    public String processLogout(HttpSession session) {
        if (session != null) {
            session.invalidate();
        }
        return "redirect:/login?logout=true";
    }

    private String validateEmployerForm(EmployerRegisterDTO form) {
        if (form.getPassword() == null || !form.getPassword().equals(form.getConfirmPassword())) {
            return "Mật khẩu xác nhận không trùng khớp!";
        }
        if (form.getPassword().length() < 6) {
            return "Mật khẩu phải có độ dài tối thiểu là 6 ký tự trở lên!";
        }
        if (form.getCompanyName() == null || form.getCompanyName().isBlank()) {
            return "Tên công ty / cửa hàng không được để trống!";
        }
        if (form.getDetailAddress() == null || form.getDetailAddress().isBlank()) {
            return "Vui lòng nhập địa chỉ chi tiết của doanh nghiệp!";
        }
        if (form.isPostFirstJob() && (form.getJobTitle() == null || form.getJobTitle().isBlank()
                || form.getJobDescription() == null || form.getJobDescription().isBlank())) {
            return "Vui lòng điền đầy đủ Tiêu đề và Mô tả công việc cho tin tuyển dụng đầu tiên!";
        }
        return null;
    }

    private String saveLogoFileIfPresent(MultipartFile logoFile, String fallbackUrl) {
        String resolvedUrl = (fallbackUrl != null && !fallbackUrl.isBlank()) ? fallbackUrl.trim() : null;
        if (logoFile == null || logoFile.isEmpty()) {
            return resolvedUrl;
        }
        String contentType = logoFile.getContentType();
        if (contentType == null || (!contentType.startsWith("image/") && !contentType.equals("image/svg+xml"))) {
            throw new IllegalArgumentException("Logo tải lên phải là tệp hình ảnh (PNG, JPG, WEBP, SVG)!");
        }
        if (logoFile.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("Dung lượng ảnh logo không được vượt quá 5MB!");
        }
        try {
            Path uploadPath = Paths.get("uploads", "logos").toAbsolutePath().normalize();
            Files.createDirectories(uploadPath);
            String original = logoFile.getOriginalFilename();
            String ext = (original != null && original.contains("."))
                    ? original.substring(original.lastIndexOf(".")).toLowerCase()
                    : ".jpg";
            String safeName = "logo_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;
            Files.copy(logoFile.getInputStream(), uploadPath.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/logos/" + safeName;
        } catch (Exception ex) {
            log.warn("Không thể lưu tệp logo khi đăng ký doanh nghiệp: {}", ex.getMessage());
            return resolvedUrl;
        }
    }

    private void populateEmployerRegisterMetadata(Model model) {
        model.addAttribute("canThoDistricts", CompanyJobController.CAN_THO_DISTRICTS);
        model.addAttribute("popularShifts", CompanyJobController.POPULAR_SHIFTS);
        model.addAttribute("jobTypes", CompanyJobController.JOB_TYPES);
        List<JobCategory> categories = Collections.emptyList();
        if (jobCategoryService != null) {
            try {
                categories = jobCategoryService.getAllActiveCategories();
            } catch (Exception ex) {
                log.warn("Không thể tải danh mục nghề nghiệp: {}", ex.getMessage());
            }
        }
        model.addAttribute("categories", categories);
    }

    // Giữ lại dữ liệu người dùng đã nhập khi biểu mẫu phát sinh lỗi
    private void preserveFormData(Model model, String fullName, String username, String email, String phone, String role) {
        model.addAttribute("fullName", fullName);
        model.addAttribute("username", username);
        model.addAttribute("email", email);
        model.addAttribute("phone", phone);
        model.addAttribute("role", role);
    }
}
