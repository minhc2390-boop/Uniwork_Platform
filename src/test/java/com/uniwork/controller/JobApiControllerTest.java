package com.uniwork.controller;

import com.uniwork.dto.JobResponseDTO;
import com.uniwork.dto.JobSearchDTO;
import com.uniwork.exception.ResourceNotFoundException;
import com.uniwork.service.JobPostingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test JobApiController - Trả DTO thay Entity LAZY & Chặn lộ tin ẩn (Hùng Anh)")
class JobApiControllerTest {

    @Mock
    private JobPostingService jobPostingService;

    @InjectMocks
    private JobApiController jobApiController;

    private MockMvc mockMvc;
    private JobResponseDTO sampleDto;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(jobApiController).build();
        sampleDto = JobResponseDTO.builder()
                .id(1L)
                .title("Pha chế ca sáng")
                .salaryRange("25.000đ/giờ")
                .location("Quận Ninh Kiều, TP. Cần Thơ")
                .jobType("Part-time")
                .status("ACTIVE")
                .deadline(LocalDate.now().plusDays(15))
                .createdAt(LocalDateTime.now())
                .employerId(10L)
                .companyName("Highlands Coffee")
                .categoryId(2L)
                .categoryName("F&B")
                .build();
    }

    @Test
    @DisplayName("GET /api/jobs trả về danh sách JobResponseDTO dạng JSON")
    void should_ReturnJobDTOList_When_GetAllJobs() throws Exception {
        when(jobPostingService.getAllActiveJobDTOs()).thenReturn(List.of(sampleDto));

        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].companyName").value("Highlands Coffee"))
                .andExpect(jsonPath("$.data[0].categoryName").value("F&B"));
    }

    @Test
    @DisplayName("GET /api/jobs/{id} gọi getPublicJobDTOById trả về JobResponseDTO công khai")
    void should_ReturnJobDTO_When_GetPublicJobById() throws Exception {
        when(jobPostingService.getPublicJobDTOById(1L)).thenReturn(sampleDto);

        mockMvc.perform(get("/api/jobs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.title").value("Pha chế ca sáng"));
    }

    @Test
    @DisplayName("GET /api/jobs/{id} trả về 404 khi tin chưa duyệt hoặc công ty bị khóa")
    void should_Return404_When_JobNotPublic() throws Exception {
        when(jobPostingService.getPublicJobDTOById(99L))
                .thenThrow(new ResourceNotFoundException("Tin tuyển dụng không tồn tại hoặc chưa được công khai"));

        mockMvc.perform(get("/api/jobs/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("POST /api/jobs/search trả về danh sách JobResponseDTO dạng JSON")
    void should_ReturnJobDTOList_When_SearchJobs() throws Exception {
        when(jobPostingService.searchJobDTOs(any(JobSearchDTO.class))).thenReturn(List.of(sampleDto));

        mockMvc.perform(post("/api/jobs/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keyword\":\"Pha chế\",\"categoryId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].title").value("Pha chế ca sáng"));
    }
}
