package com.uniwork.controller;

import com.uniwork.entity.Employer;
import com.uniwork.service.CompanyReviewService;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.JobPostingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final JobPostingService jobPostingService;
    private final JobCategoryService jobCategoryService;
    private final EmployerService employerService;
    private final CompanyReviewService companyReviewService;

    @GetMapping({"/", "/home"})
    public String index(Model model) {
        List<Employer> approvedEmployers = employerService.getEmployersByStatus("APPROVED");
        List<Employer> featuredEmployers = approvedEmployers.stream().limit(4).toList();

        model.addAttribute("latestJobs", jobPostingService.getLatestJobs());
        model.addAttribute("categories", jobCategoryService.getAllActiveCategories());
        model.addAttribute("totalEmployers", approvedEmployers.size());
        model.addAttribute("featuredEmployers", featuredEmployers);
        model.addAttribute("totalReviews", companyReviewService.getAllReviews().size());
        return "index";
    }
}
