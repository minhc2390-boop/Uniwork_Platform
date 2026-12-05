package com.uniwork.controller;

import com.uniwork.dto.JobResponseDTO;
import com.uniwork.dto.JobSearchDTO;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobApplicationService;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.JobPostingService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/jobs")
@RequiredArgsConstructor
public class JobController {

    private final JobPostingService jobPostingService;
    private final JobCategoryService jobCategoryService;
    private final JobApplicationService jobApplicationService;
    private final EmployerService employerService;

    @GetMapping
    public String listJobs(@ModelAttribute JobSearchDTO searchDTO,
                           @RequestParam(value = "page", defaultValue = "0") int page,
                           Model model) {
        if (page < 0) {
            page = 0;
        }
        int pageSize = 10;
        Pageable pageable = PageRequest.of(page, pageSize);
        Page<JobPosting> jobPage = jobPostingService.searchJobsPaged(searchDTO, pageable);

        List<Employer> approvedEmployers = employerService.getEmployersByStatus("APPROVED");

        model.addAttribute("jobPage", jobPage);
        model.addAttribute("jobs", jobPage.getContent());
        model.addAttribute("currentPage", jobPage.getNumber());
        model.addAttribute("totalPages", jobPage.getTotalPages());
        model.addAttribute("totalElements", jobPage.getTotalElements());
        model.addAttribute("pageSize", pageSize);
        model.addAttribute("categories", jobCategoryService.getAllActiveCategories());
        model.addAttribute("employers", approvedEmployers);
        model.addAttribute("searchDTO", searchDTO);
        return "jobs/list";
    }

    /**
     * Trang chi tiết việc làm — sử dụng JobResponseDTO để tránh LazyInitializationException
     * và chỉ cho phép truy cập tin ACTIVE của doanh nghiệp APPROVED.
     */
    @GetMapping("/{id}")
    public String jobDetail(@PathVariable("id") Long id, HttpSession session, Model model) {
        JobResponseDTO job = jobPostingService.getPublicJobDTOById(id);
        jobPostingService.incrementViewCount(id);
        job.setViewCount((job.getViewCount() != null ? job.getViewCount() : 0) + 1);
        model.addAttribute("job", job);

        User currentUser = (User) session.getAttribute("currentUser");
        model.addAttribute("currentUser", currentUser);

        boolean hasApplied = false;
        if (currentUser != null && currentUser.getId() != null && currentUser.getRole() == Role.STUDENT) {
            try {
                hasApplied = jobApplicationService.hasApplied(currentUser.getId(), id);
            } catch (Exception e) {
                hasApplied = false;
            }
        }
        model.addAttribute("hasApplied", hasApplied);

        return "jobs/detail";
    }
}
