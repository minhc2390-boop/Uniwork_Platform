package com.uniwork.controller;

import com.uniwork.entity.Employer;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.SystemConfig;
import com.uniwork.entity.User;
import com.uniwork.repository.EmployerRepository;
import com.uniwork.repository.JobApplicationRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.repository.SystemConfigRepository;
import com.uniwork.repository.UserRepository;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobPostingService;
import com.uniwork.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Controller Phân hệ Quản Trị Tối Cao (Super Admin Portal)
 * Quản lý kiểm duyệt công ty, giám sát tin tuyển dụng, chế tài 1-click khóa công ty vi phạm,
 * và thống kê báo cáo toàn sàn TP. Cần Thơ.
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final EmployerService employerService;
    private final EmployerRepository employerRepository;
    private final JobPostingService jobPostingService;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserService userService;
    private final UserRepository userRepository;
    private final SystemConfigRepository systemConfigRepository;

    private User getAuthenticatedSuperAdmin(HttpSession session) {
        if (session == null) return null;
        User user = (User) session.getAttribute("currentUser");
        if (user == null || user.getRole() != Role.SUPER_ADMIN) {
            return null;
        }
        return user;
    }

    /**
     * Dashboard tổng quan Super Admin
     */
    @GetMapping({"", "/", "/dashboard"})
    public String dashboard(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng đăng nhập với tài khoản Super Admin (Quản trị viên tối cao) để truy cập!");
            return "redirect:/login";
        }

        long totalCompanies = employerService.countTotalEmployers();
        long pendingCompanies = employerService.countEmployersByStatus("PENDING");
        long approvedCompanies = employerService.countEmployersByStatus("APPROVED");
        long lockedCompanies = employerService.countEmployersByStatus("LOCKED");
        long totalJobs = jobPostingRepository.count();
        long totalApplications = jobApplicationRepository.count();

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("totalCompanies", totalCompanies);
        model.addAttribute("pendingCompanies", pendingCompanies);
        model.addAttribute("approvedCompanies", approvedCompanies);
        model.addAttribute("lockedCompanies", lockedCompanies);
        model.addAttribute("totalJobs", totalJobs);
        model.addAttribute("totalApplications", totalApplications);
        model.addAttribute("employedRate", "86.4%");

        List<Employer> recentEmployers = employerService.getAllEmployers().stream().limit(6).toList();
        List<JobPosting> latestJobs = jobPostingService.getLatestJobs();

        model.addAttribute("recentEmployers", recentEmployers);
        model.addAttribute("latestJobs", latestJobs);

        return "admin/dashboard";
    }

    /**
     * Danh sách kiểm duyệt và quản lý doanh nghiệp
     */
    @GetMapping("/companies")
    public String listCompanies(@RequestParam(value = "status", defaultValue = "ALL") String status,
                                HttpSession session,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) {
            return "redirect:/login";
        }

        List<Employer> companies = employerService.getEmployersByStatus(status);
        long pendingCount = employerService.countEmployersByStatus("PENDING");
        long approvedCount = employerService.countEmployersByStatus("APPROVED");
        long lockedCount = employerService.countEmployersByStatus("LOCKED");
        long totalCount = employerService.countTotalEmployers();

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("companies", companies);
        model.addAttribute("currentStatus", status.toUpperCase());
        model.addAttribute("pendingCount", pendingCount);
        model.addAttribute("approvedCount", approvedCount);
        model.addAttribute("lockedCount", lockedCount);
        model.addAttribute("totalCount", totalCount);

        return "admin/companies/list";
    }

    /**
     * Phê duyệt hồ sơ công ty
     */
    @PostMapping("/companies/{id}/approve")
    public String approveCompany(@PathVariable("id") Long id,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            Employer approved = employerService.approveEmployer(id);
            redirectAttributes.addFlashAttribute("success",
                    "Đã PHÊ DUYỆT thành công hồ sơ của '" + approved.getCompanyName() + "'. Doanh nghiệp hiện có thể đăng tin tuyển dụng sinh viên!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi phê duyệt: " + ex.getMessage());
        }
        return "redirect:/admin/companies";
    }

    /**
     * Chế tài: 1-click Khóa công ty vi phạm chính sách / lừa đảo sinh viên Cần Thơ
     */
    @PostMapping("/companies/{id}/lock")
    public String lockCompany(@PathVariable("id") Long id,
                              @RequestParam(value = "reason", required = false) String reason,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            Employer locked = employerService.lockEmployer(id);
            redirectAttributes.addFlashAttribute("warning",
                    "Đã kích hoạt chế tài KHÓA 1-CLICK đối với '" + locked.getCompanyName() + "'. Mọi bài đăng của đơn vị này đã bị tạm ngừng hiển thị!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi khóa: " + ex.getMessage());
        }
        return "redirect:/admin/companies";
    }

    /**
     * Mở khóa doanh nghiệp
     */
    @PostMapping("/companies/{id}/unlock")
    public String unlockCompany(@PathVariable("id") Long id,
                                HttpSession session,
                                RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            Employer unlocked = employerService.unlockEmployer(id);
            redirectAttributes.addFlashAttribute("success",
                    "Đã MỞ KHÓA thành công cho doanh nghiệp: " + unlocked.getCompanyName());
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi mở khóa: " + ex.getMessage());
        }
        return "redirect:/admin/companies";
    }

    /**
     * Giám sát bài đăng tuyển dụng toàn TP. Cần Thơ
     */
    @GetMapping("/jobs")
    public String monitorJobs(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        List<JobPosting> allJobs = jobPostingRepository.findAll();
        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("jobs", allJobs);
        model.addAttribute("totalJobs", allJobs.size());

        return "admin/jobs/list";
    }

    /**
     * Kiểm duyệt & Giám sát bài đăng tuyển dụng (dữ liệu thật từ CSDL)
     */
    @GetMapping("/jobs/moderation")
    public String jobModeration(@RequestParam(value = "status", defaultValue = "ALL") String status,
                                HttpSession session,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        List<JobPosting> allJobs = jobPostingRepository.findAllByOrderByCreatedAtDesc();
        long activeJobsCount = jobPostingRepository.countByStatus("ACTIVE");
        long pendingJobsCount = jobPostingRepository.countByStatus("PENDING");
        long reportedJobsCount = jobPostingRepository.countByStatus("REPORTED");
        long rejectedJobsCount = jobPostingRepository.countByStatus("REJECTED")
                + jobPostingRepository.countByStatus("HIDDEN")
                + jobPostingRepository.countByStatus("CLOSED");

        String filterStatus = status != null ? status.trim().toUpperCase() : "ALL";
        List<JobPosting> moderationJobs = allJobs.stream()
                .filter(job -> {
                    if ("ALL".equals(filterStatus)) {
                        return true;
                    }
                    if ("NEEDS_REVIEW".equals(filterStatus)) {
                        return "PENDING".equalsIgnoreCase(job.getStatus())
                                || "REPORTED".equalsIgnoreCase(job.getStatus());
                    }
                    if ("RESTRICTED".equals(filterStatus)) {
                        return "REJECTED".equalsIgnoreCase(job.getStatus())
                                || "HIDDEN".equalsIgnoreCase(job.getStatus())
                                || "CLOSED".equalsIgnoreCase(job.getStatus());
                    }
                    return filterStatus.equalsIgnoreCase(job.getStatus());
                })
                .sorted(Comparator.comparingInt(this::moderationPriority))
                .toList();

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("jobs", moderationJobs);
        model.addAttribute("totalJobs", allJobs.size());
        model.addAttribute("activeJobsCount", activeJobsCount);
        model.addAttribute("moderationPendingCount", pendingJobsCount);
        model.addAttribute("reportedJobsCount", reportedJobsCount);
        model.addAttribute("rejectedJobsCount", rejectedJobsCount);
        model.addAttribute("currentStatus", filterStatus);

        return "admin/jobs/moderation";
    }

    private int moderationPriority(JobPosting job) {
        if (job == null || job.getStatus() == null) return 99;
        return switch (job.getStatus().toUpperCase()) {
            case "REPORTED" -> 0;
            case "PENDING" -> 1;
            case "HIDDEN" -> 2;
            case "REJECTED" -> 3;
            case "CLOSED" -> 4;
            default -> 5;
        };
    }

    /**
     * Phê duyệt tin tuyển dụng -> ACTIVE
     */
    @PostMapping("/jobs/{id}/approve")
    public String approveJob(@PathVariable("id") Long id,
                             HttpSession session,
                             RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            JobPosting job = jobPostingService.getJobById(id);
            job.setStatus("ACTIVE");
            jobPostingService.saveJob(job);
            log.info("Super Admin '{}' đã DUYỆT tin tuyển dụng #JOB-{} ({})", superAdmin.getUsername(), id, job.getTitle());
            redirectAttributes.addFlashAttribute("success",
                    "Đã phê duyệt tin tuyển dụng #JOB-" + id + " ('" + job.getTitle() + "') hiển thị công khai!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi duyệt tin: " + ex.getMessage());
        }
        return "redirect:/admin/jobs/moderation";
    }

    /**
     * Ẩn tin tuyển dụng -> HIDDEN
     */
    @PostMapping("/jobs/{id}/hide")
    public String hideJob(@PathVariable("id") Long id,
                          HttpSession session,
                          RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            JobPosting job = jobPostingService.getJobById(id);
            job.setStatus("HIDDEN");
            jobPostingService.saveJob(job);
            log.info("Super Admin '{}' đã ẨN tin tuyển dụng #JOB-{} ({})", superAdmin.getUsername(), id, job.getTitle());
            redirectAttributes.addFlashAttribute("warning",
                    "Đã ẩn tin tuyển dụng #JOB-" + id + " ('" + job.getTitle() + "') khỏi sàn việc làm.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi ẩn tin: " + ex.getMessage());
        }
        return "redirect:/admin/jobs/moderation";
    }

    /**
     * Từ chối / Gỡ tin tuyển dụng vi phạm -> REJECTED
     */
    @PostMapping("/jobs/{id}/reject")
    public String rejectJob(@PathVariable("id") Long id,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            JobPosting job = jobPostingService.getJobById(id);
            job.setStatus("REJECTED");
            jobPostingService.saveJob(job);
            log.warn("Super Admin '{}' đã TỪ CHỐI tin tuyển dụng #JOB-{} ({})", superAdmin.getUsername(), id, job.getTitle());
            redirectAttributes.addFlashAttribute("warning",
                    "Đã từ chối / gỡ tin tuyển dụng #JOB-" + id + " ('" + job.getTitle() + "').");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi từ chối tin: " + ex.getMessage());
        }
        return "redirect:/admin/jobs/moderation";
    }

    /**
     * Khóa vĩnh viễn tin tuyển dụng vi phạm -> CLOSED
     */
    @PostMapping("/jobs/{id}/lock")
    public String lockJob(@PathVariable("id") Long id,
                          HttpSession session,
                          RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            JobPosting job = jobPostingService.getJobById(id);
            job.setStatus("CLOSED");
            jobPostingService.saveJob(job);
            log.warn("Super Admin '{}' đã KHÓA tin tuyển dụng #JOB-{} ({})", superAdmin.getUsername(), id, job.getTitle());
            redirectAttributes.addFlashAttribute("warning",
                    "Đã khóa tin tuyển dụng #JOB-" + id + " ('" + job.getTitle() + "'). Tin đã ngừng hiển thị.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi khi khóa tin: " + ex.getMessage());
        }
        return "redirect:/admin/jobs/moderation";
    }

    /**
     * Báo cáo tổng sàn Cần Thơ (Thống kê toàn diện)
     */
    @GetMapping("/reports")
    public String reports(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("totalCompanies", employerService.countTotalEmployers());
        model.addAttribute("totalJobs", jobPostingRepository.count());
        model.addAttribute("totalApplications", jobApplicationRepository.count());
        model.addAttribute("employedRate", "86.4%");

        return "admin/reports";
    }

    /**
     * Quản lý danh sách tài khoản doanh nghiệp (COMPANY_ADMIN)
     */
    @GetMapping("/users/companies")
    public String listCompanyUsers(@RequestParam(value = "status", defaultValue = "ALL") String status,
                                   @RequestParam(value = "keyword", required = false) String keyword,
                                   HttpSession session,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) {
            return "redirect:/login";
        }

        List<User> companyUsers = userService.searchUsers(Role.COMPANY_ADMIN, status, keyword);
        for (User u : companyUsers) {
            if (u.getCompany() == null) {
                employerRepository.findByUserId(u.getId()).ifPresent(u::setCompany);
            }
        }

        long totalCount = userService.countUsersByRole(Role.COMPANY_ADMIN);
        long activeCount = userService.countUsersByRoleAndStatus(Role.COMPANY_ADMIN, true);
        long lockedCount = userService.countUsersByRoleAndStatus(Role.COMPANY_ADMIN, false);

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("users", companyUsers);
        model.addAttribute("currentStatus", status.toUpperCase());
        model.addAttribute("keyword", keyword != null ? keyword.trim() : "");
        model.addAttribute("totalCount", totalCount);
        model.addAttribute("activeCount", activeCount);
        model.addAttribute("lockedCount", lockedCount);

        return "admin/users/companies";
    }

    /**
     * Quản lý danh sách tài khoản khách hàng / sinh viên (STUDENT)
     */
    @GetMapping("/users/students")
    public String listStudentUsers(@RequestParam(value = "status", defaultValue = "ALL") String status,
                                   @RequestParam(value = "keyword", required = false) String keyword,
                                   HttpSession session,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) {
            return "redirect:/login";
        }

        List<User> studentUsers = userService.searchUsers(Role.STUDENT, status, keyword);
        long totalCount = userService.countUsersByRole(Role.STUDENT);
        long activeCount = userService.countUsersByRoleAndStatus(Role.STUDENT, true);
        long lockedCount = userService.countUsersByRoleAndStatus(Role.STUDENT, false);

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("users", studentUsers);
        model.addAttribute("currentStatus", status.toUpperCase());
        model.addAttribute("keyword", keyword != null ? keyword.trim() : "");
        model.addAttribute("totalCount", totalCount);
        model.addAttribute("activeCount", activeCount);
        model.addAttribute("lockedCount", lockedCount);

        return "admin/users/students";
    }

    /**
     * Khóa hoặc Mở khóa tài khoản người dùng
     */
    @PostMapping("/users/{id}/toggle-status")
    public String toggleUserStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "redirectType", defaultValue = "companies") String redirectType,
                                   HttpSession session,
                                   RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            User updated = userService.toggleUserStatus(id);
            if (Boolean.TRUE.equals(updated.getActive())) {
                redirectAttributes.addFlashAttribute("success",
                        "Đã MỞ KHÓA thành công tài khoản: '" + updated.getUsername() + "' (" + updated.getFullName() + ")");
            } else {
                redirectAttributes.addFlashAttribute("warning",
                        "Đã KHÓA tài khoản: '" + updated.getUsername() + "'. Người dùng này sẽ không thể đăng nhập vào hệ thống!");
            }
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi xử lý tài khoản: " + ex.getMessage());
        }

        return "redirect:/admin/users/" + redirectType;
    }

    /**
     * Đặt lại mật khẩu tài khoản về mặc định 123456
     */
    @PostMapping("/users/{id}/reset-password")
    public String resetUserPassword(@PathVariable("id") Long id,
                                    @RequestParam(value = "redirectType", defaultValue = "companies") String redirectType,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            User updated = userService.resetUserPassword(id, "123456");
            redirectAttributes.addFlashAttribute("success",
                    "Đã đặt lại mật khẩu cho tài khoản '" + updated.getUsername() + "' về mặc định '123456' thành công!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi đặt lại mật khẩu: " + ex.getMessage());
        }

        return "redirect:/admin/users/" + redirectType;
    }

    /**
     * Quản lý danh sách tài khoản quản trị (SUPER_ADMIN)
     */
    @GetMapping("/users/admins")
    public String listAdminUsers(@RequestParam(value = "status", defaultValue = "ALL") String status,
                                 @RequestParam(value = "keyword", required = false) String keyword,
                                 HttpSession session,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        List<User> adminUsers = userService.searchUsers(Role.SUPER_ADMIN, status, keyword);
        long totalCount = userService.countUsersByRole(Role.SUPER_ADMIN);
        long activeCount = userService.countUsersByRoleAndStatus(Role.SUPER_ADMIN, true);
        long lockedCount = userService.countUsersByRoleAndStatus(Role.SUPER_ADMIN, false);

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("users", adminUsers);
        model.addAttribute("currentStatus", status.toUpperCase());
        model.addAttribute("keyword", keyword != null ? keyword.trim() : "");
        model.addAttribute("totalCount", totalCount);
        model.addAttribute("activeCount", activeCount);
        model.addAttribute("lockedCount", lockedCount);

        return "admin/users/admins";
    }

    /**
     * Cấu hình hệ thống (Đọc dữ liệu thật từ CSDL)
     */
    @GetMapping("/settings")
    public String settings(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        SystemConfig config = getOrCreateSystemConfig();
        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("config", config);
        return "admin/settings";
    }

    /**
     * Lưu cấu hình hệ thống vào CSDL (bind gọn qua @ModelAttribute SystemConfig)
     */
    @PostMapping("/settings")
    public String saveSettings(@ModelAttribute SystemConfig formConfig,
                               HttpSession session,
                               RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            SystemConfig config = getOrCreateSystemConfig();
            if (formConfig.getSiteName() != null && !formConfig.getSiteName().isBlank()) {
                config.setSiteName(formConfig.getSiteName().trim());
            }
            if (formConfig.getSupportEmail() != null && !formConfig.getSupportEmail().isBlank()) {
                config.setSupportEmail(formConfig.getSupportEmail().trim());
            }
            if (formConfig.getHotline() != null && !formConfig.getHotline().isBlank()) {
                config.setHotline(formConfig.getHotline().trim());
            }
            if (formConfig.getOfficeAddress() != null && !formConfig.getOfficeAddress().isBlank()) {
                config.setOfficeAddress(formConfig.getOfficeAddress().trim());
            }
            config.setSiteStatus("MAINTENANCE".equalsIgnoreCase(formConfig.getSiteStatus()) ? "MAINTENANCE" : "ONLINE");
            config.setJobsPerPage(clamp(formConfig.getJobsPerPage(), 5, 50, 10));
            config.setJobExpiryDays(clamp(formConfig.getJobExpiryDays(), 7, 90, 30));
            config.setRequireCompanyApproval(Boolean.TRUE.equals(formConfig.getRequireCompanyApproval()));
            config.setEnableOneClickLock(Boolean.TRUE.equals(formConfig.getEnableOneClickLock()));
            config.setBlacklistKeywords(formConfig.getBlacklistKeywords() != null ? formConfig.getBlacklistKeywords().trim() : "");
            config.setSessionTimeoutMinutes(clamp(formConfig.getSessionTimeoutMinutes(), 15, 240, 60));
            config.setMinPasswordLength(clamp(formConfig.getMinPasswordLength(), 6, 16, 6));
            config.setEnableAdminAuditLog(Boolean.TRUE.equals(formConfig.getEnableAdminAuditLog()));
            config.setUpdatedAt(LocalDateTime.now());

            systemConfigRepository.save(config);
            log.info("Super Admin '{}' đã cập nhật cấu hình hệ thống thành công.", superAdmin.getUsername());
            redirectAttributes.addFlashAttribute("success", "Đã lưu toàn bộ cấu hình hệ thống vào cơ sở dữ liệu thành công!");
        } catch (Exception ex) {
            log.error("Lỗi khi lưu cấu hình hệ thống: {}", ex.getMessage(), ex);
            redirectAttributes.addFlashAttribute("error", "Không thể lưu cấu hình hệ thống: " + ex.getMessage());
        }

        return "redirect:/admin/settings";
    }

    private int clamp(Integer value, int min, int max, int defaultVal) {
        int v = (value != null) ? value : defaultVal;
        return Math.max(min, Math.min(max, v));
    }

    private SystemConfig getOrCreateSystemConfig() {
        return systemConfigRepository.findFirstByOrderByIdAsc()
                .orElseGet(() -> systemConfigRepository.save(SystemConfig.builder().build()));
    }

    /**
     * Hồ sơ cá nhân Super Admin
     */
    @GetMapping("/profile")
    public String adminProfile(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng đăng nhập với tài khoản Super Admin để truy cập!");
            return "redirect:/login";
        }

        User freshUser = userRepository.findById(superAdmin.getId()).orElse(superAdmin);
        model.addAttribute("superAdmin", freshUser);
        model.addAttribute("user", freshUser);
        return "admin/profile";
    }

    /**
     * Cập nhật thông tin cá nhân Super Admin
     */
    @PostMapping("/profile/update")
    public String updateAdminProfile(@RequestParam("fullName") String fullName,
                                     @RequestParam(value = "email", required = false) String email,
                                     @RequestParam(value = "phone", required = false) String phone,
                                     HttpSession session,
                                     RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            User user = userRepository.findById(superAdmin.getId()).orElse(superAdmin);
            user.setFullName(fullName);
            if (email != null && !email.isBlank()) {
                user.setEmail(email.trim());
            }
            if (phone != null && !phone.isBlank()) {
                user.setPhone(phone.trim());
            }
            userRepository.save(user);
            session.setAttribute("currentUser", user);
            redirectAttributes.addFlashAttribute("success", "Cập nhật thông tin cá nhân Super Admin thành công!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi cập nhật: " + ex.getMessage());
        }

        return "redirect:/admin/profile";
    }

    /**
     * Đổi mật khẩu Super Admin
     */
    @PostMapping("/profile/change-password")
    public String changeAdminPassword(@RequestParam("currentPassword") String currentPassword,
                                      @RequestParam("newPassword") String newPassword,
                                      @RequestParam("confirmPassword") String confirmPassword,
                                      HttpSession session,
                                      RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) return "redirect:/login";

        try {
            User user = userRepository.findById(superAdmin.getId()).orElse(superAdmin);
            if (!user.getPassword().equalsIgnoreCase(currentPassword)) {
                redirectAttributes.addFlashAttribute("error", "Mật khẩu hiện tại không chính xác!");
                return "redirect:/admin/profile";
            }
            if (!newPassword.equals(confirmPassword)) {
                redirectAttributes.addFlashAttribute("error", "Mật khẩu mới và xác nhận mật khẩu không trùng khớp!");
                return "redirect:/admin/profile";
            }
            if (newPassword.length() < 6) {
                redirectAttributes.addFlashAttribute("error", "Mật khẩu mới phải dài từ 6 ký tự trở lên!");
                return "redirect:/admin/profile";
            }

            user.setPassword(newPassword);
            userRepository.save(user);
            session.setAttribute("currentUser", user);
            redirectAttributes.addFlashAttribute("success", "Đổi mật khẩu Super Admin thành công!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi đổi mật khẩu: " + ex.getMessage());
        }

        return "redirect:/admin/profile";
    }
}
