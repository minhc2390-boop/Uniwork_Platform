package com.uniwork.controller;

import com.uniwork.entity.CompanyReview;
import com.uniwork.entity.Employer;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.exception.ResourceNotFoundException;
import com.uniwork.service.CompanyReviewService;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobPostingService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Controller Hồ sơ Công ty & Đánh giá (Public Company Profile & Reviews)
 * Dành cho sinh viên xem thông tin chi nhánh Cần Thơ, việc làm mở và viết đánh giá / chấm sao.
 */
@Controller
@RequestMapping("/companies")
@RequiredArgsConstructor
@Slf4j
public class CompanyProfileController {

    private final EmployerService employerService;
    private final JobPostingService jobPostingService;
    private final CompanyReviewService companyReviewService;

    /**
     * Danh bạ các doanh nghiệp đối tác tại Cần Thơ (chỉ hiển thị công ty APPROVED)
     */
    @GetMapping
    public String listCompanies(@RequestParam(value = "keyword", required = false) String keyword,
                                Model model) {
        List<Employer> approvedEmployers = employerService.getEmployersByStatus("APPROVED");
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim().toLowerCase();
            approvedEmployers = approvedEmployers.stream()
                    .filter(e -> (e.getCompanyName() != null && e.getCompanyName().toLowerCase().contains(kw))
                            || (e.getAddress() != null && e.getAddress().toLowerCase().contains(kw))
                            || (e.getDescription() != null && e.getDescription().toLowerCase().contains(kw)))
                    .toList();
        }

        model.addAttribute("companies", approvedEmployers);
        model.addAttribute("keyword", keyword);
        model.addAttribute("totalCompanies", approvedEmployers.size());
        return "companies/list";
    }

    /**
     * Chi tiết hồ sơ công ty (Company Profile - chỉ mở cho công ty APPROVED)
     */
    @GetMapping("/{id}")
    public String companyDetail(@PathVariable("id") Long id,
                                HttpSession session,
                                Model model) {
        Employer employer = employerService.getEmployerById(id);
        if (!"APPROVED".equalsIgnoreCase(employer.getStatus())) {
            throw new ResourceNotFoundException("Hồ sơ doanh nghiệp không tồn tại hoặc chưa được phê duyệt!");
        }
        List<JobPosting> activeJobs = jobPostingService.getJobsByEmployerIdAndStatus(id, "ACTIVE");
        List<CompanyReview> reviews = companyReviewService.getReviewsByEmployerId(id);

        double averageRating = reviews.isEmpty() ? 4.8 : reviews.stream().mapToInt(CompanyReview::getRating).average().orElse(4.8);
        long fiveStarCount = reviews.stream().filter(r -> r.getRating() != null && r.getRating() == 5).count();
        long recommendPercent = reviews.isEmpty() ? 96 : Math.round((double) reviews.stream().filter(r -> r.getRating() != null && r.getRating() >= 4).count() / reviews.size() * 100);

        User currentUser = (session != null) ? (User) session.getAttribute("currentUser") : null;

        model.addAttribute("employer", employer);
        model.addAttribute("activeJobs", activeJobs);
        model.addAttribute("reviews", reviews);
        model.addAttribute("totalReviews", reviews.size());
        model.addAttribute("averageRating", String.format("%.1f", averageRating));
        model.addAttribute("recommendPercent", recommendPercent);
        model.addAttribute("fiveStarCount", fiveStarCount);
        model.addAttribute("currentUser", currentUser);

        return "companies/detail";
    }

    /**
     * Sinh viên gửi đánh giá & chấm sao cho Doanh nghiệp
     */
    @PostMapping("/{id}/reviews")
    public String submitReview(@PathVariable("id") Long id,
                               @RequestParam("rating") Integer rating,
                               @RequestParam("title") String title,
                               @RequestParam("content") String content,
                               @RequestParam(value = "salaryRating", defaultValue = "Đúng hạn") String salaryRating,
                               @RequestParam(value = "environmentRating", defaultValue = "Thân thiện hỗ trợ") String environmentRating,
                               HttpSession session,
                               RedirectAttributes redirectAttributes) {
        User currentUser = (session != null) ? (User) session.getAttribute("currentUser") : null;
        if (currentUser == null) {
            redirectAttributes.addFlashAttribute("error", "Vui lòng đăng nhập với tài khoản Sinh viên để gửi đánh giá & chấm sao cho doanh nghiệp!");
            return "redirect:/login";
        }
        if (currentUser.getRole() != Role.STUDENT) {
            redirectAttributes.addFlashAttribute("error", "Chỉ tài khoản Sinh viên (STUDENT) mới có quyền gửi đánh giá doanh nghiệp!");
            return "redirect:/companies/" + id + "#reviews";
        }

        try {
            companyReviewService.createReview(id, currentUser, rating, title, content, salaryRating, environmentRating);

            redirectAttributes.addFlashAttribute("success",
                    "Cảm ơn bạn đã gửi đánh giá! Nhận xét của bạn giúp cộng đồng sinh viên Cần Thơ có cái nhìn minh bạch và chính xác nhất.");
        } catch (Exception ex) {
            log.error("Lỗi khi lưu đánh giá: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("error", "Lỗi gửi đánh giá: " + ex.getMessage());
        }

        return "redirect:/companies/" + id + "#reviews";
    }
}
