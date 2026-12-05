package com.uniwork.controller;

import com.uniwork.dto.ApiResponse;
import com.uniwork.dto.JobResponseDTO;
import com.uniwork.dto.JobSearchDTO;
import com.uniwork.exception.ResourceNotFoundException;
import com.uniwork.service.JobPostingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API Controller phục vụ tìm kiếm và truy vấn dữ liệu dạng JSON (Chuẩn Java 5 REST)
 */
@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class JobApiController {

    private final JobPostingService jobPostingService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<JobResponseDTO>>> getAllJobs() {
        List<JobResponseDTO> jobs = jobPostingService.getAllActiveJobDTOs();
        return ResponseEntity.ok(ApiResponse.ok(jobs, "Lấy danh sách việc làm thành công"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobResponseDTO>> getJobById(@PathVariable Long id) {
        JobResponseDTO job = jobPostingService.getPublicJobDTOById(id);
        return ResponseEntity.ok(ApiResponse.ok(job, "Lấy thông tin chi tiết việc làm thành công"));
    }

    @PostMapping("/search")
    public ResponseEntity<ApiResponse<List<JobResponseDTO>>> searchJobs(@RequestBody(required = false) JobSearchDTO searchDTO) {
        List<JobResponseDTO> jobs = jobPostingService.searchJobDTOs(searchDTO);
        return ResponseEntity.ok(ApiResponse.ok(jobs, "Tìm kiếm việc làm thành công"));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.fail(ex.getMessage()));
    }
}
