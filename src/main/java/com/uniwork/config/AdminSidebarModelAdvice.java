package com.uniwork.config;

import com.uniwork.controller.AdminController;
import com.uniwork.controller.FinanceViewController;
import com.uniwork.repository.EmployerRepository;
import com.uniwork.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Tự động nạp các chỉ số động từ CSDL cho Sidebar Super Admin Portal
 */
@ControllerAdvice(assignableTypes = {AdminController.class, FinanceViewController.class})
@RequiredArgsConstructor
public class AdminSidebarModelAdvice {

    private final EmployerRepository employerRepository;
    private final JobPostingRepository jobPostingRepository;

    @ModelAttribute
    public void populateAdminSidebarCounts(Model model) {
        long pendingCompaniesCount = employerRepository.countByStatus("PENDING");
        long totalCompaniesCount = employerRepository.count();
        long totalJobsCount = jobPostingRepository.count();
        long pendingJobsCount = jobPostingRepository.countByStatus("PENDING")
                + jobPostingRepository.countByStatus("REPORTED");

        model.addAttribute("pendingCompaniesCount", pendingCompaniesCount);
        model.addAttribute("totalCompaniesCount", totalCompaniesCount);
        model.addAttribute("totalJobsCount", totalJobsCount);
        model.addAttribute("pendingJobsCount", pendingJobsCount);
        model.addAttribute("pendingInvoicesCount", 0L);
    }
}
