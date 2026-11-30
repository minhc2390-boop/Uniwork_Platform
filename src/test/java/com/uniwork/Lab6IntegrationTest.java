package com.uniwork;

import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.EmployerRepository;
import com.uniwork.repository.JobCategoryRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.repository.UserRepository;
import com.uniwork.service.JobCategoryService;
import com.uniwork.service.JobPostingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Kiểm thử tích hợp Lab 6 trên dự án UniWork")
class Lab6IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JobCategoryService jobCategoryService;

    @Autowired
    private JobPostingService jobPostingService;

    @Autowired
    private JobCategoryRepository jobCategoryRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private EmployerRepository employerRepository;

    @Autowired
    private UserRepository userRepository;

    private MockHttpSession buildSuperAdminSession() {
        User admin = userRepository.findByUsername("superadmin").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("superadmin_test")
                        .password("123456")
                        .fullName("Admin Test")
                        .email("admintest@uniwork.edu.vn")
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("currentUser", admin);
        return session;
    }

    @Test
    @DisplayName("CRUD Danh mục ngành nghề (JobCategory), Sort & Pagination, và chặn xóa khóa ngoại")
    void categoryCrudSortPaginationAndForeignKeyCheck() throws Exception {
        MockHttpSession session = buildSuperAdminSession();

        mockMvc.perform(post("/admin/categories/create")
                        .session(session)
                        .param("code", "LOGISTICS_TEST")
                        .param("name", "Giao Hàng & Kho Vận Test")
                        .param("description", "Nhóm việc kho vận")
                        .param("active", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/categories"))
                .andExpect(flash().attributeExists("success"));

        JobCategory created = jobCategoryRepository.findByCode("LOGISTICS_TEST").orElseThrow();

        mockMvc.perform(get("/admin/categories/edit/" + created.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/categories/index"))
                .andExpect(model().attributeExists("form", "categoryPage"));

        mockMvc.perform(post("/admin/categories/update")
                        .session(session)
                        .param("id", created.getId().toString())
                        .param("code", "LOGISTICS_TEST")
                        .param("name", "Kho Vận & Logistics Updated")
                        .param("active", "true"))
                .andExpect(status().is3xxRedirection());

        assertEquals("Kho Vận & Logistics Updated", jobCategoryService.getCategoryById(created.getId()).getName());

        User empUser = userRepository.save(User.builder()
                .username("emp_lab6_test")
                .password("123456")
                .fullName("Employer Test")
                .email("emp_lab6@uniwork.edu.vn")
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());
        Employer emp = employerRepository.save(Employer.builder()
                .user(empUser)
                .companyName("Công ty Test Lab 6")
                .address("Quận Ninh Kiều, TP. Cần Thơ")
                .status("APPROVED")
                .build());
        jobPostingRepository.save(JobPosting.builder()
                .title("Nhân viên kho test")
                .description("Mô tả")
                .location("Quận Ninh Kiều")
                .jobType("Part-time")
                .employer(emp)
                .category(created)
                .status("ACTIVE")
                .build());

        assertThrows(IllegalStateException.class, () -> jobCategoryService.deleteCategoryById(created.getId()));

        mockMvc.perform(get("/admin/categories/delete/" + created.getId()).session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("warning"));
        assertTrue(jobCategoryRepository.existsById(created.getId()));

        var page = jobCategoryService.getCategoriesPage(0, 4, "name", "asc");
        assertTrue(page.getContent().size() <= 4);
    }

    @Test
    @DisplayName("Admin Jobs và Public Jobs hỗ trợ Sort + Pageable đúng")
    void adminAndPublicJobsSupportSortAndPagination() throws Exception {
        MockHttpSession session = buildSuperAdminSession();

        mockMvc.perform(get("/admin/jobs")
                        .session(session)
                        .param("page", "0")
                        .param("sort", "title")
                        .param("dir", "asc"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/jobs/list"))
                .andExpect(model().attributeExists("jobPage", "sortField", "sortDir"));

        mockMvc.perform(get("/jobs")
                        .param("page", "0")
                        .param("sort", "viewCount")
                        .param("dir", "desc"))
                .andExpect(status().isOk())
                .andExpect(view().name("jobs/list"))
                .andExpect(model().attribute("sortField", "viewCount"))
                .andExpect(model().attribute("sortDir", "desc"));

        assertNotNull(jobPostingService.getAllJobsPaged(0, 4, "createdAt", "desc"));
    }
}
