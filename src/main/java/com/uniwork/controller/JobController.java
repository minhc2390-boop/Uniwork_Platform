package com.uniwork.controller;

import com.uniwork.dto.JobSearchDTO;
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
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Set;

@Controller
@RequestMapping("/jobs")
@RequiredArgsConstructor
public class JobController {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("createdAt", "viewCount", "title", "deadline");

    private final JobPostingService jobPostingService;
    private final JobCategoryService jobCategoryService;
    private final JobApplicationService jobApplicationService;
    private final EmployerService employerService;

    @GetMapping
    public String listJobs(@ModelAttribute JobSearchDTO searchDTO,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "sort", defaultValue = "createdAt") String sort,
            @RequestParam(value = "dir", defaultValue = "desc") String dir,
            Model model) {
        if (page < 0) {
            page = 0;
        }
        String safeSort = ALLOWED_SORT_FIELDS.contains(sort) ? sort : "createdAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(dir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String safeDir = direction == Sort.Direction.ASC ? "asc" : "desc";

        int pageSize = 10;
        Pageable pageable = PageRequest.of(page, pageSize, Sort.by(direction, safeSort));
        Page<JobPosting> jobPage = jobPostingService.searchJobsPaged(searchDTO, pageable);

        model.addAttribute("jobPage", jobPage);
        model.addAttribute("jobs", jobPage.getContent());
        model.addAttribute("currentPage", jobPage.getNumber());
        model.addAttribute("totalPages", jobPage.getTotalPages());
        model.addAttribute("totalElements", jobPage.getTotalElements());
        model.addAttribute("pageSize", pageSize);
        model.addAttribute("sortField", safeSort);
        model.addAttribute("sortDir", safeDir);
        model.addAttribute("categories", jobCategoryService.getAllActiveCategories());
        model.addAttribute("employers", employerService.getPublicApprovedEmployers());
        model.addAttribute("searchDTO", searchDTO);
        return "jobs/list";
    }

    /**
     * Trang chi tiết việc làm — VY thêm logic kiểm tra sinh viên đã nộp chưa
     * để hiển thị đúng trạng thái nút ứng tuyển trên giao diện.
     */
    @GetMapping("/{id}")
    public String jobDetail(@PathVariable("id") Long id,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {
        JobPosting job = jobPostingService.getJobById(id);
        if (!"ACTIVE".equalsIgnoreCase(job.getStatus())
                || (job.getEmployer() != null && !"APPROVED".equalsIgnoreCase(job.getEmployer().getStatus()))) {
            redirectAttributes.addFlashAttribute("error",
                    "Tin tuyển dụng này không còn hiển thị công khai trên hệ thống.");
            return "redirect:/jobs";
        }
        jobPostingService.incrementViewCount(id);
        model.addAttribute("job", job);

        // Lấy thông tin người dùng hiện tại từ session (VY — phục vụ form ứng tuyển)
        User currentUser = (User) session.getAttribute("currentUser");
        model.addAttribute("currentUser", currentUser);

        // Kiểm tra sinh viên đã nộp đơn ứng tuyển cho bài đăng này chưa
        boolean hasApplied = false;
        if (currentUser != null && currentUser.getId() != null && currentUser.getRole() == Role.STUDENT) {
            try {
                hasApplied = jobApplicationService.hasApplied(currentUser.getId(), id);
            } catch (Exception e) {
                // An toàn: nếu có lỗi thì mặc định chưa nộp
                hasApplied = false;
            }
        }
        model.addAttribute("hasApplied", hasApplied);

        return "jobs/detail";
    }
}
