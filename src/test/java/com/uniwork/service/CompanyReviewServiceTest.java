package com.uniwork.service;

import com.uniwork.entity.CompanyReview;
import com.uniwork.entity.Employer;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.CompanyReviewRepository;
import com.uniwork.service.impl.CompanyReviewServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test CompanyReviewService (Hùng Anh)")
class CompanyReviewServiceTest {

    @Mock
    private CompanyReviewRepository companyReviewRepository;

    @Mock
    private EmployerService employerService;

    @InjectMocks
    private CompanyReviewServiceImpl companyReviewService;

    @Test
    @DisplayName("Lấy danh sách đánh giá theo employerId")
    void should_GetReviewsByEmployerId() {
        CompanyReview review = CompanyReview.builder().id(1L).title("Tốt").rating(5).build();
        when(companyReviewRepository.findByEmployerIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(review));

        List<CompanyReview> result = companyReviewService.getReviewsByEmployerId(10L);

        assertEquals(1, result.size());
        assertEquals("Tốt", result.get(0).getTitle());
    }

    @Test
    @DisplayName("Tạo đánh giá doanh nghiệp chuẩn hóa số sao 1..5")
    void should_CreateReview_WithClampedRating() {
        Employer employer = Employer.builder().id(10L).companyName("Highlands").status("APPROVED").build();
        User student = User.builder().id(2L).username("sv01").fullName("Nguyễn Sinh Viên").role(Role.STUDENT).build();

        when(employerService.getEmployerById(10L)).thenReturn(employer);
        when(companyReviewRepository.save(any(CompanyReview.class))).thenAnswer(inv -> inv.getArgument(0));

        CompanyReview saved = companyReviewService.createReview(
                10L, student, 9, " Môi trường tốt ", " Lương đúng hạn ", "Đúng hạn", "Thân thiện");

        assertEquals(5, saved.getRating());
        assertEquals("Môi trường tốt", saved.getTitle());
        assertEquals("Lương đúng hạn", saved.getContent());
        assertEquals("Nguyễn Sinh Viên", saved.getStudentName());
        assertTrue(saved.getVerifiedStudent());
        verify(companyReviewRepository, times(1)).save(any(CompanyReview.class));
    }
}
