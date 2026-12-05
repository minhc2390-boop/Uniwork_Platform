package com.uniwork.controller;

import com.uniwork.entity.CompanyReview;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.repository.CompanyReviewRepository;
import com.uniwork.repository.UserRepository;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.JobPostingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private final JobPostingService jobPostingService;
    private final JobCategoryService jobCategoryService;
    private final EmployerService employerService;
    private final UserRepository userRepository;
    private final CompanyReviewRepository companyReviewRepository;

    @GetMapping({ "/", "/home" })
    public String index(Model model) {
        List<JobPosting> allActiveJobs = jobPostingService.getAllActiveJobs();
        List<JobPosting> latestJobs = jobPostingService.getLatestJobs();
        List<JobCategory> categories = jobCategoryService.getAllActiveCategories();
        List<Employer> activeEmployers = employerService.getPublicApprovedEmployers();
        List<Employer> featuredEmployers = activeEmployers.stream().limit(4).toList();

        Map<Long, Long> categoryJobCounts = allActiveJobs.stream()
                .filter(j -> j.getCategory() != null && j.getCategory().getId() != null)
                .collect(Collectors.groupingBy(j -> j.getCategory().getId(), Collectors.counting()));

        Map<Long, Long> employerJobCounts = allActiveJobs.stream()
                .filter(j -> j.getEmployer() != null && j.getEmployer().getId() != null)
                .collect(Collectors.groupingBy(j -> j.getEmployer().getId(), Collectors.counting()));

        List<CompanyReview> recentReviews = companyReviewRepository.findTop3PublicOrderByCreatedAtDesc();

        model.addAttribute("latestJobs", latestJobs);
        model.addAttribute("categories", categories);
        model.addAttribute("categoryJobCounts", categoryJobCounts);
        model.addAttribute("featuredEmployers", featuredEmployers);
        model.addAttribute("employerJobCounts", employerJobCounts);
        model.addAttribute("recentReviews", recentReviews);

        model.addAttribute("totalJobs", allActiveJobs.size());
        model.addAttribute("totalEmployers", activeEmployers.size());
        model.addAttribute("totalStudents", userRepository.countByRole(Role.STUDENT));
        model.addAttribute("totalCategories", categories.size());
        return "index";
    }

    @GetMapping("/privacy-policy")
    public String privacyPolicy() {
        return "privacy-policy";
    }

    @GetMapping("/terms")
    public String termsOfService() {
        return "terms";
    }
}
