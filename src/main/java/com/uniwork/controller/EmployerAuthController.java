package com.uniwork.controller;

import com.uniwork.dto.EmployerRegisterDTO;
import com.uniwork.entity.Employer;
import com.uniwork.service.EmployerService;
import com.uniwork.service.JobCategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

// Controller riêng xử lý cổng nhà tuyển dụng
@Controller
@RequiredArgsConstructor
@Slf4j
public class EmployerAuthController {

    private final EmployerService employerService;

    @GetMapping("/employer/register")
    public String showEmployerRegisterForm(Model model) {
        model.addAttribute("employerRegisterDTO", new EmployerRegisterDTO());
        return "employer/register";
    }

    @PostMapping("/employer/register")
    public String processEmployerRegister(@ModelAttribute("employerRegisterDTO") EmployerRegisterDTO dto, Model model,
            RedirectAttributes redirectAttributes) {
        try {
            Employer savedEmployer = employerService.registerEmployerAccount(dto);

            String successMessage = "Đăng ký doanh nghiệp '" + savedEmployer.getCompanyName()
                    + "' thành công! Hồ sơ đang chờ Super Admin duyệt (PENDING). Sau khi được duyệt, vui lòng đăng nhập và mua gói dịch vụ để đăng tin tuyển dụng.";
            redirectAttributes.addFlashAttribute("success", successMessage);
            return "redirect:/login";
        } catch (IllegalArgumentException ex) {
            dto.setPassword(null);
            dto.setConfirmPassword(null);
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("employerRegisterDTO", dto);
            return "employer/register";
        } catch (Exception ex) {
            log.error("Lỗi khi đăng ký tài khoản nhà tuyển dụng: ", ex);
            dto.setPassword(null);
            dto.setConfirmPassword(null);
            model.addAttribute("error", "Đã xảy ra lỗi khi gửi hồ sơ doanh nghiệp. Vui lòng thử lại!");
            model.addAttribute("employerRegisterDTO", dto);
            return "employer/register";
        }
    }
}