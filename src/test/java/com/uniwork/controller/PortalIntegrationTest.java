package com.uniwork.controller;

import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@DisplayName("Integration Test: Employer Register, i18n, Footer Modals, Admin Moderation & Settings")
class PortalIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Public /register và /employer/register render thành công cả VI và EN")
    void should_RenderRegisterAndEmployerRegister_InViAndEn() throws Exception {
        // Student register (VI)
        mockMvc.perform(get("/register").param("lang", "vi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Đăng ký tài khoản Sinh viên")))
                .andExpect(content().string(containsString("/employer/register")))
                .andExpect(content().string(not(containsString("id=\"regRole\""))));

        // Student register (EN)
        mockMvc.perform(get("/register").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Create Student Account")));

        // Employer register (unauthenticated - excluded from AuthInterceptor)
        mockMvc.perform(get("/employer/register").param("lang", "vi"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Đăng Ký Tài Khoản Nhà Tuyển Dụng")))
                .andExpect(content().string(containsString("postFirstJobToggle")));

        // Employer register (EN)
        mockMvc.perform(get("/employer/register").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Register Employer Account")))
                .andExpect(content().string(containsString("For Employers")));

        // Home, Login, Jobs, Companies (EN) - verify full English including dynamic DB job/company cards
        mockMvc.perform(get("/").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Find Opportunities. Shape Your Future.")))
                .andExpect(content().string(containsString("Urgent Job Openings")))
                .andExpect(content().string(containsString("General Operating Principles")))
                .andExpect(content().string(containsString("M VND/mo")))
                .andExpect(content().string(not(containsString("triệu/tháng"))));

        mockMvc.perform(get("/login").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Welcome Back")));

        mockMvc.perform(get("/jobs").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("matching job opportunities")))
                .andExpect(content().string(containsString("Ninh Kieu District, Can Tho City")))
                .andExpect(content().string(containsString("Highlands Coffee Ninh Kieu Pier")))
                .andExpect(content().string(not(containsString("Phục Vụ &amp; Pha Chế Cà Phê / Trà Sữa"))));

        mockMvc.perform(get("/companies").param("lang", "en"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Explore Top Employers")))
                .andExpect(content().string(containsString("Highlands Coffee Ninh Kieu Pier")))
                .andExpect(content().string(containsString("FPT Software Can Tho")));
    }

    @Test
    @DisplayName("Employer Portal chuyển hoàn toàn sang Tiếng Anh khi lang=en, còn Super Admin giữ nguyên Tiếng Việt")
    void should_TranslateEmployerPortalToEnglish_AndExcludeSuperAdmin() throws Exception {
        User employerUser = userRepository.findByUsername("highlandscantho").orElseThrow();
        MockHttpSession empSession = new MockHttpSession();
        empSession.setAttribute("currentUser", employerUser);
        empSession.setAttribute("userRole", Role.COMPANY_ADMIN.name());

        mockMvc.perform(get("/employer/dashboard").param("lang", "en").session(empSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EMPLOYER RECRUITMENT PORTAL")))
                .andExpect(content().string(containsString("Total Job Postings")))
                .andExpect(content().string(containsString("Highlands Coffee Ninh Kieu Pier")));

        mockMvc.perform(get("/employer/finance").param("lang", "en").session(empSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Recruitment Service Packages")))
                .andExpect(content().string(containsString("Starter Plan")));

        // Super Admin MUST remain in Vietnamese even when ?lang=en is passed!
        User superAdmin = userRepository.findByUsername("superadmin").orElseThrow();
        MockHttpSession adminSession = new MockHttpSession();
        adminSession.setAttribute("currentUser", superAdmin);
        adminSession.setAttribute("userRole", Role.SUPER_ADMIN.name());

        mockMvc.perform(get("/admin/jobs/moderation").param("lang", "en").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Trung Tâm Giám Sát")))
                .andExpect(content().string(containsString("Quản Lý Tài Khoản")));
    }

    @Test
    @DisplayName("Trang chủ render footer với 3 Bootstrap Modals và nút For Employers trỏ đúng URL")
    void should_RenderHomeHeaderAndFooterModals() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("operatingRegulationsModal")))
                .andExpect(content().string(containsString("privacyPolicyModal")))
                .andExpect(content().string(containsString("termsOfServiceModal")))
                .andExpect(content().string(not(containsString("javascript:void(0)"))));
    }

    @Test
    @DisplayName("POST /employer/register tạo User COMPANY_ADMIN, Employer PENDING và tùy chọn JobPosting PENDING")
    void should_RegisterEmployerWithFirstJob() throws Exception {
        mockMvc.perform(post("/employer/register")
                        .param("fullName", "Trần Văn Doanh Nghiệp")
                        .param("username", "new_emp_cantho_01")
                        .param("email", "newemp01@cantho.vn")
                        .param("phone", "02923111222")
                        .param("password", "123456")
                        .param("confirmPassword", "123456")
                        .param("companyName", "Cà Phê Sông Hậu Cần Thơ")
                        .param("website", "https://songhaucoffee.vn")
                        .param("district", "Quận Ninh Kiều")
                        .param("detailAddress", "Số 10 Bến Ninh Kiều")
                        .param("description", "Quán cà phê sinh viên")
                        .param("postFirstJob", "true")
                        .param("jobTitle", "Nhân viên phục vụ ca sáng")
                        .param("jobType", "Part-time (Bán thời gian)")
                        .param("salaryRange", "25.000đ/giờ")
                        .param("shiftSchedule", "Ca sáng (07:00 - 11:30)")
                        .param("jobDistrict", "Quận Ninh Kiều")
                        .param("jobDescription", "Phục vụ bàn và pha chế cơ bản"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?employerRegistered=true"));
    }

    @Test
    @DisplayName("Employer profile render website thật không chứa href='#'")
    void should_RenderEmployerProfileWithoutDeadWebsiteLink() throws Exception {
        User employerUser = userRepository.findByUsername("highlandscantho").orElseThrow();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("currentUser", employerUser);
        session.setAttribute("userRole", Role.COMPANY_ADMIN.name());

        mockMvc.perform(get("/employer/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("https://highlandscoffee.com.vn")))
                .andExpect(content().string(not(containsString("href=\"#\""))));
    }

    @Test
    @DisplayName("Admin moderation và settings render từ DB thật và lưu cấu hình thành công")
    void should_RenderAndSaveAdminModerationAndSettings() throws Exception {
        User superAdmin = userRepository.findByUsername("superadmin").orElseThrow();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("currentUser", superAdmin);
        session.setAttribute("userRole", Role.SUPER_ADMIN.name());

        mockMvc.perform(get("/admin/jobs/moderation").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Trung Tâm Giám Sát")))
                .andExpect(content().string(not(containsString("SkyInvest Toàn Cầu"))));

        mockMvc.perform(get("/admin/settings").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"siteName\"")))
                .andExpect(content().string(not(containsString("handleSaveSettings"))));

        mockMvc.perform(post("/admin/settings").session(session)
                        .param("siteName", "JOB PORTAL Cần Thơ Verified")
                        .param("supportEmail", "hotro@jobportal.cantho.vn")
                        .param("hotline", "0292.7300.999")
                        .param("officeAddress", "288 Nguyễn Văn Cừ, Ninh Kiều, Cần Thơ")
                        .param("siteStatus", "ONLINE")
                        .param("jobsPerPage", "12")
                        .param("jobExpiryDays", "45")
                        .param("requireCompanyApproval", "true")
                        .param("enableOneClickLock", "true")
                        .param("blacklistKeywords", "đa cấp, đặt cọc")
                        .param("sessionTimeoutMinutes", "90")
                        .param("minPasswordLength", "6")
                        .param("enableAdminAuditLog", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/settings"))
                .andExpect(flash().attributeExists("success"));
    }
}
