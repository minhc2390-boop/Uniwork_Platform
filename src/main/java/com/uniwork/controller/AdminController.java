package com.uniwork.controller;

import com.uniwork.entity.Employer;
import com.uniwork.entity.FinanceTransaction;
import com.uniwork.entity.JobApplication;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.EmployerService;
import com.uniwork.service.FinanceTransactionService;
import com.uniwork.service.JobApplicationService;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.JobPostingService;
import com.uniwork.service.UserService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Controller Phân hệ Quản Trị Tối Cao (Super Admin Portal)
 * Tuân thủ mô hình 3 tầng: Controller -> Service -> Repository -> Database.
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final EmployerService employerService;
    private final JobPostingService jobPostingService;
    private final JobApplicationService jobApplicationService;
    private final JobCategoryService jobCategoryService;
    private final FinanceTransactionService financeTransactionService;
    private final UserService userService;

    private User getAuthenticatedSuperAdmin(HttpSession session) {
        if (session == null)
            return null;
        User user = (User) session.getAttribute("currentUser");
        if (user == null || user.getRole() != Role.SUPER_ADMIN) {
            return null;
        }
        return user;
    }

    /**
     * Dashboard tổng quan Super Admin
     */
    @GetMapping({ "", "/", "/dashboard" })
    public String dashboard(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null) {
            redirectAttributes.addFlashAttribute("error",
                    "Vui lòng đăng nhập với tài khoản Super Admin (Quản trị viên tối cao) để truy cập!");
            return "redirect:/login";
        }

        long totalCompanies = employerService.countTotalEmployers();
        long pendingCompanies = employerService.countEmployersByStatus("PENDING");
        long approvedCompanies = employerService.countEmployersByStatus("APPROVED");
        long lockedCompanies = employerService.countEmployersByStatus("LOCKED");
        long totalJobs = jobPostingService.countAllJobs();
        long totalApplications = jobApplicationService.countAllApplications();
        long studentCount = userService.countUsersByRole(Role.STUDENT);
        long companyAdminCount = userService.countUsersByRole(Role.COMPANY_ADMIN);
        long adminCount = userService.countUsersByRole(Role.SUPER_ADMIN);

        List<Employer> pendingEmployersList = employerService.getEmployersByStatus("PENDING");
        List<FinanceTransaction> pendingTransactions = financeTransactionService
                .getAllTransactionsOrderByCreatedAtDesc()
                .stream().filter(t -> "PENDING".equals(t.getStatus())).limit(5).toList();

        List<JobPosting> allJobs = jobPostingService.getAllJobs();
        var allApps = jobApplicationService.getAllApplications();
        List<String> trendLabels = new ArrayList<>();
        List<Long> trendJobs = new ArrayList<>();
        List<Long> trendApps = new ArrayList<>();
        YearMonth currentYm = YearMonth.now();
        DateTimeFormatter ymFmt = DateTimeFormatter.ofPattern("MM/yyyy");
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = currentYm.minusMonths(i);
            trendLabels.add("T" + ym.format(ymFmt));
            trendJobs.add(allJobs.stream()
                    .filter(j -> j.getCreatedAt() != null && YearMonth.from(j.getCreatedAt()).equals(ym))
                    .count());
            trendApps.add(allApps.stream()
                    .filter(a -> a.getAppliedAt() != null && YearMonth.from(a.getAppliedAt()).equals(ym))
                    .count());
        }

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("totalCompanies", totalCompanies);
        model.addAttribute("pendingCompanies", pendingCompanies);
        model.addAttribute("approvedCompanies", approvedCompanies);
        model.addAttribute("lockedCompanies", lockedCompanies);
        model.addAttribute("totalJobs", totalJobs);
        model.addAttribute("totalApplications", totalApplications);
        model.addAttribute("employedRate", calculateEmployedRate(totalApplications));
        model.addAttribute("studentCount", studentCount);
        model.addAttribute("companyAdminCount", companyAdminCount);
        model.addAttribute("adminCount", adminCount);
        model.addAttribute("pendingEmployersList", pendingEmployersList);
        model.addAttribute("pendingTransactions", pendingTransactions);
        model.addAttribute("trendLabels", trendLabels);
        model.addAttribute("trendJobs", trendJobs);
        model.addAttribute("trendApps", trendApps);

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
        if (superAdmin == null)
            return "redirect:/login";

        try {
            Employer approved = employerService.approveEmployer(id);
            redirectAttributes.addFlashAttribute("success",
                    "Đã PHÊ DUYỆT thành công hồ sơ của '" + approved.getCompanyName()
                            + "'. Doanh nghiệp hiện có thể đăng tin tuyển dụng sinh viên!");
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
        if (superAdmin == null)
            return "redirect:/login";

        try {
            Employer locked = employerService.lockEmployer(id);
            redirectAttributes.addFlashAttribute("warning",
                    "Đã kích hoạt chế tài KHÓA 1-CLICK đối với '" + locked.getCompanyName()
                            + "'. Mọi bài đăng của đơn vị này đã bị tạm ngừng hiển thị!");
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
        if (superAdmin == null)
            return "redirect:/login";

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
     * Giám sát & Quản lý tin tuyển dụng toàn hệ thống (Hỗ trợ Sắp xếp Sort & Phân
     * trang Pageable)
     */
    @GetMapping("/jobs")
    public String monitorJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "desc") String dir,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        String normalizedDir = "asc".equalsIgnoreCase(dir) ? "asc" : "desc";
        String reverseDir = "asc".equalsIgnoreCase(normalizedDir) ? "desc" : "asc";

        Page<JobPosting> jobPage = jobPostingService.getAllJobsPaged(page, 4, sort, normalizedDir);
        List<JobPosting> allJobs = jobPostingService.getAllJobs();
        long activeJobsCount = allJobs.stream().filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus())).count();
        long partTimeJobsCount = allJobs.stream().filter(j -> j.getJobType() != null
                && (j.getJobType().toLowerCase().contains("part") || j.getJobType().toLowerCase().contains("ca xoay")))
                .count();
        long internJobsCount = allJobs.stream()
                .filter(j -> j.getJobType() != null && (j.getJobType().toLowerCase().contains("intern")
                        || j.getJobType().toLowerCase().contains("thực tập")))
                .count();

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("jobPage", jobPage);
        model.addAttribute("jobs", jobPage.getContent());
        model.addAttribute("sortField", sort);
        model.addAttribute("sortDir", normalizedDir);
        model.addAttribute("reverseDir", reverseDir);
        model.addAttribute("totalJobs", allJobs.size());
        model.addAttribute("activeJobsCount", activeJobsCount);
        model.addAttribute("partTimeJobsCount", partTimeJobsCount);
        model.addAttribute("internJobsCount", internJobsCount);

        return "admin/jobs/list";
    }

    @PostMapping("/jobs/{id}/toggle-status")
    public String toggleJobStatusByAdmin(
            @PathVariable("id") Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "desc") String dir,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        try {
            JobPosting updated = jobPostingService.adminToggleJobStatus(id);
            redirectAttributes.addFlashAttribute("success",
                    "Đã chuyển trạng thái tin #" + updated.getId() + " sang " + updated.getStatus() + ".");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Không thể đổi trạng thái tin: " + ex.getMessage());
        }
        return "redirect:/admin/jobs?page=" + page + "&sort=" + sort + "&dir=" + dir;
    }

    /**
     * CRUD Danh mục ngành nghề (Lab 6: CRUD + Sort + Pagination + Service Layer)
     */
    @GetMapping("/categories")
    public String listCategories(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "id") String sort,
            @RequestParam(defaultValue = "asc") String dir,
            HttpSession session,
            Model model) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        if (!model.containsAttribute("form")) {
            JobCategory empty = new JobCategory();
            empty.setActive(Boolean.TRUE);
            model.addAttribute("form", empty);
        }
        populateCategoryPageModel(model, superAdmin, page, sort, dir);
        return "admin/categories/index";
    }

    @GetMapping("/categories/edit/{id}")
    public String editCategory(
            @PathVariable("id") Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "id") String sort,
            @RequestParam(defaultValue = "asc") String dir,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        try {
            model.addAttribute("form", jobCategoryService.getCategoryById(id));
            populateCategoryPageModel(model, superAdmin, page, sort, dir);
            return "admin/categories/index";
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/categories";
        }
    }

    @PostMapping("/categories/create")
    public String createCategory(
            @ModelAttribute("form") JobCategory form,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        try {
            JobCategory saved = jobCategoryService.createCategory(form);
            redirectAttributes.addFlashAttribute("success",
                    "Đã thêm danh mục mới \"" + saved.getName() + "\" (Code: " + saved.getCode() + ").");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/categories";
    }

    @PostMapping("/categories/update")
    public String updateCategory(
            @ModelAttribute("form") JobCategory form,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "id") String sort,
            @RequestParam(defaultValue = "asc") String dir,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        try {
            JobCategory updated = jobCategoryService.updateCategory(form);
            redirectAttributes.addFlashAttribute("success",
                    "Đã cập nhật danh mục \"" + updated.getName() + "\" (ID: " + updated.getId() + ").");
            return "redirect:/admin/categories/edit/" + updated.getId() + "?page=" + page + "&sort=" + sort + "&dir="
                    + dir;
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/categories";
        }
    }

    @RequestMapping("/categories/delete/{id}")
    public String deleteCategory(
            @PathVariable("id") Long id,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        try {
            jobCategoryService.deleteCategoryById(id);
            redirectAttributes.addFlashAttribute("success", "Đã xóa danh mục ID: " + id + ".");
        } catch (IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("warning", ex.getMessage());
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa danh mục: " + ex.getMessage());
        }
        return "redirect:/admin/categories";
    }

    @GetMapping("/categories/reset")
    public String resetCategoryForm() {
        return "redirect:/admin/categories";
    }

    private void populateCategoryPageModel(Model model, User superAdmin, int page, String sort, String dir) {
        String normalizedDir = "desc".equalsIgnoreCase(dir) ? "desc" : "asc";
        String reverseDir = "asc".equalsIgnoreCase(normalizedDir) ? "desc" : "asc";
        Page<JobCategory> categoryPage = jobCategoryService.getCategoriesPage(page, 4, sort, normalizedDir);
        List<JobCategory> allCats = jobCategoryService.getAllCategories();

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("categoryPage", categoryPage);
        model.addAttribute("categories", categoryPage.getContent());
        model.addAttribute("sortField", sort);
        model.addAttribute("sortDir", normalizedDir);
        model.addAttribute("reverseDir", reverseDir);
        model.addAttribute("totalCategories", allCats.size());
        model.addAttribute("activeCategoriesCount",
                allCats.stream().filter(c -> Boolean.TRUE.equals(c.getActive())).count());
    }

    /**
     * Kiểm duyệt & Giám sát bài đăng vi phạm
     */
    @GetMapping("/jobs/moderation")
    public String jobModeration(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        List<JobPosting> allJobs = jobPostingService.getAllJobs();
        long activeJobsCount = allJobs.stream().filter(j -> "ACTIVE".equalsIgnoreCase(j.getStatus())).count();
        long hiddenJobsCount = allJobs.stream().filter(j -> "HIDDEN".equalsIgnoreCase(j.getStatus())).count();
        long expiredJobsCount = allJobs.stream().filter(j -> "EXPIRED".equalsIgnoreCase(j.getStatus())).count();
        List<JobPosting> flaggedJobs = allJobs.stream()
                .filter(AdminController::isFlaggedForModeration)
                .toList();

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("jobs", allJobs);
        model.addAttribute("totalJobs", allJobs.size());
        model.addAttribute("activeJobsCount", activeJobsCount);
        model.addAttribute("hiddenJobsCount", hiddenJobsCount);
        model.addAttribute("expiredJobsCount", expiredJobsCount);
        model.addAttribute("flaggedJobs", flaggedJobs);

        return "admin/jobs/moderation";
    }

    /**
     * Báo cáo tổng sàn Cần Thơ (Thống kê toàn diện)
     */
    @GetMapping("/reports")
    public String reports(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        List<JobPosting> allJobs = jobPostingService.getAllJobs();
        long totalJobsCount = allJobs.size();
        long totalApplications = jobApplicationService.countAllApplications();

        long ninhKieuCount = 0;
        long caiRangCount = 0;
        long binhThuyCount = 0;
        long otherDistrictCount = 0;

        long partTimeCount = 0;
        long internCount = 0;
        long otherTypeCount = 0;

        for (JobPosting job : allJobs) {
            String loc = job.getLocation() != null ? job.getLocation().toLowerCase() : "";
            if (loc.contains("ninh kiều")) {
                ninhKieuCount++;
            } else if (loc.contains("cái răng")) {
                caiRangCount++;
            } else if (loc.contains("bình thủy")) {
                binhThuyCount++;
            } else {
                otherDistrictCount++;
            }

            String type = job.getJobType() != null ? job.getJobType().toLowerCase() : "";
            if (type.contains("part-time") || type.contains("bán thời gian") || type.contains("ca xoay")) {
                partTimeCount++;
            } else if (type.contains("thực tập") || type.contains("intern")) {
                internCount++;
            } else {
                otherTypeCount++;
            }
        }

        model.addAttribute("superAdmin", superAdmin);
        model.addAttribute("totalCompanies", employerService.countTotalEmployers());
        model.addAttribute("totalJobs", totalJobsCount);
        model.addAttribute("totalApplications", totalApplications);
        model.addAttribute("employedRate", calculateEmployedRate(totalApplications));

        model.addAttribute("ninhKieuCount", ninhKieuCount);
        model.addAttribute("ninhKieuPct", toPercent(ninhKieuCount, totalJobsCount));
        model.addAttribute("caiRangCount", caiRangCount);
        model.addAttribute("caiRangPct", toPercent(caiRangCount, totalJobsCount));
        model.addAttribute("binhThuyCount", binhThuyCount);
        model.addAttribute("binhThuyPct", toPercent(binhThuyCount, totalJobsCount));
        model.addAttribute("otherDistrictCount", otherDistrictCount);
        model.addAttribute("otherDistrictPct", toPercent(otherDistrictCount, totalJobsCount));

        model.addAttribute("partTimePct", toPercent(partTimeCount, totalJobsCount));
        model.addAttribute("internPct", toPercent(internCount, totalJobsCount));
        model.addAttribute("otherTypePct", toPercent(otherTypeCount, totalJobsCount));

        List<User> allUsers = userService.getAllUsers();
        List<String> growthLabels = new ArrayList<>();
        List<Long> growthStudents = new ArrayList<>();
        List<Long> growthCompanies = new ArrayList<>();
        YearMonth curYm = YearMonth.now();
        DateTimeFormatter ymFmt = DateTimeFormatter.ofPattern("MM/yyyy");
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = curYm.minusMonths(i);
            growthLabels.add("T" + ym.format(ymFmt));
            growthStudents.add(allUsers.stream()
                    .filter(u -> u.getRole() == Role.STUDENT && u.getCreatedAt() != null
                            && YearMonth.from(u.getCreatedAt()).equals(ym))
                    .count());
            growthCompanies.add(allUsers.stream()
                    .filter(u -> u.getRole() == Role.COMPANY_ADMIN && u.getCreatedAt() != null
                            && YearMonth.from(u.getCreatedAt()).equals(ym))
                    .count());
        }

        List<JobCategory> categories = jobCategoryService.getAllCategories();
        List<String> categoryLabels = new ArrayList<>();
        List<Long> categoryCounts = new ArrayList<>();
        for (JobCategory cat : categories) {
            categoryLabels.add(cat.getName());
            categoryCounts.add(allJobs.stream()
                    .filter(j -> j.getCategory() != null && cat.getId().equals(j.getCategory().getId()))
                    .count());
        }

        model.addAttribute("growthLabels", growthLabels);
        model.addAttribute("growthStudents", growthStudents);
        model.addAttribute("growthCompanies", growthCompanies);
        model.addAttribute("categoryLabels", categoryLabels);
        model.addAttribute("categoryCounts", categoryCounts);

        return "admin/reports";
    }

    private String calculateEmployedRate(long totalApplications) {
        if (totalApplications <= 0) {
            return "0%";
        }
        long acceptedCount = jobApplicationService.countApplicationsByStatus("ACCEPTED");
        double rate = (double) acceptedCount * 100.0 / totalApplications;
        return String.format(java.util.Locale.US, "%.1f%%", rate);
    }

    private long toPercent(long count, long total) {
        return total > 0 ? Math.round((double) count * 100.0 / total) : 0L;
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
                employerService.findByUserId(u.getId()).ifPresent(u::setCompany);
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
        List<User> allStudents = userService.getUsersByRole(Role.STUDENT);
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        long newThisWeekCount = allStudents.stream()
                .filter(u -> u.getCreatedAt() != null && !u.getCreatedAt().isBefore(sevenDaysAgo))
                .count();
        long withPhoneCount = allStudents.stream()
                .filter(u -> u.getPhone() != null && !u.getPhone().isBlank())
                .count();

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
        model.addAttribute("newThisWeekCount", newThisWeekCount);
        model.addAttribute("withPhoneCount", withPhoneCount);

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
        if (superAdmin == null)
            return "redirect:/login";

        try {
            User updated = userService.toggleUserStatus(id);
            if (Boolean.TRUE.equals(updated.getActive())) {
                redirectAttributes.addFlashAttribute("success",
                        "Đã MỞ KHÓA thành công tài khoản: '" + updated.getUsername() + "' (" + updated.getFullName()
                                + ")");
            } else {
                redirectAttributes.addFlashAttribute("warning",
                        "Đã KHÓA tài khoản: '" + updated.getUsername()
                                + "'. Người dùng này sẽ không thể đăng nhập vào hệ thống!");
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
        if (superAdmin == null)
            return "redirect:/login";

        try {
            User updated = userService.resetUserPassword(id, "123456");
            redirectAttributes.addFlashAttribute("success",
                    "Đã đặt lại mật khẩu cho tài khoản '" + updated.getUsername()
                            + "' về mặc định '123456' thành công!");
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
        if (superAdmin == null)
            return "redirect:/login";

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
     * Cấu hình hệ thống
     */
    @GetMapping("/settings")
    public String settings(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        User superAdmin = getAuthenticatedSuperAdmin(session);
        if (superAdmin == null)
            return "redirect:/login";

        model.addAttribute("superAdmin", superAdmin);
        return "admin/settings";
    }

    /**
     * Điều kiện xác định tin tuyển dụng cần kiểm tra/giám sát (ẩn, hết hạn, hoặc
     * doanh nghiệp PENDING/LOCKED).
     */
    public static boolean isFlaggedForModeration(JobPosting job) {
        if (job == null) {
            return false;
        }
        return !"ACTIVE".equalsIgnoreCase(job.getStatus())
                || (job.getEmployer() != null
                        && ("LOCKED".equalsIgnoreCase(job.getEmployer().getStatus())
                                || "PENDING".equalsIgnoreCase(job.getEmployer().getStatus())));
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

        User freshUser = userService.findById(superAdmin.getId()).orElse(superAdmin);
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
        if (superAdmin == null)
            return "redirect:/login";

        try {
            User user = userService.findById(superAdmin.getId()).orElse(superAdmin);
            user.setFullName(fullName);
            if (email != null && !email.isBlank()) {
                user.setEmail(email.trim());
            }
            if (phone != null && !phone.isBlank()) {
                user.setPhone(phone.trim());
            }
            userService.saveUser(user);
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
        if (superAdmin == null)
            return "redirect:/login";

        try {
            User user = userService.findById(superAdmin.getId()).orElse(superAdmin);
            if (currentPassword == null || user.getPassword() == null || !user.getPassword().equals(currentPassword)) {
                redirectAttributes.addFlashAttribute("pwdError", "Mật khẩu hiện tại không chính xác!");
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
            userService.saveUser(user);
            session.setAttribute("currentUser", user);
            redirectAttributes.addFlashAttribute("success", "Đổi mật khẩu Super Admin thành công!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("error", "Lỗi đổi mật khẩu: " + ex.getMessage());
        }

        return "redirect:/admin/profile";
    }
}
