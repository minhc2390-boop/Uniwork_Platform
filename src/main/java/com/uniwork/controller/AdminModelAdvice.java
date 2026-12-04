package com.uniwork.controller;

import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.FinanceTransactionRepository;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobPostingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

/**
 * Cung cấp số liệu thực tế từ DB cho thanh điều hướng (sidebar) trên tất cả các trang Super Admin.
 */
@ControllerAdvice(assignableTypes = { AdminController.class, FinanceViewController.class })
@RequiredArgsConstructor
public class AdminModelAdvice {

    private final EmployerService employerService;
    private final JobPostingService jobPostingService;
    private final FinanceTransactionRepository financeTransactionRepository;

    @ModelAttribute
    public void populateAdminSidebarCounts(HttpServletRequest request, Model model) {
        if (request == null) {
            return;
        }
        String contextPath = request.getContextPath();
        String uri = request.getRequestURI();
        String path = (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath))
                ? uri.substring(contextPath.length())
                : uri;

        if (!path.startsWith("/admin")) {
            return;
        }

        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;
        if (currentUser == null || currentUser.getRole() != Role.SUPER_ADMIN) {
            return;
        }

        long totalCompanies = employerService.countTotalEmployers();
        List<JobPosting> allJobs = jobPostingService.getAllJobs();
        long moderationCount = allJobs.stream()
                .filter(AdminController::isFlaggedForModeration)
                .count();
        long pendingTransactionsCount = financeTransactionRepository.countByStatus("PENDING");

        model.addAttribute("sidebarCompaniesCount", totalCompanies);
        model.addAttribute("sidebarModerationCount", moderationCount);
        model.addAttribute("sidebarPendingTransactionsCount", pendingTransactionsCount);
    }
}
