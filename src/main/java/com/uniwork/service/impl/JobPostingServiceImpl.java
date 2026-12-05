package com.uniwork.service.impl;

import com.uniwork.dto.JobResponseDTO;
import com.uniwork.dto.JobSearchDTO;
import com.uniwork.entity.JobPosting;
import com.uniwork.exception.ResourceNotFoundException;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.service.JobPostingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Triển khai nghiệp vụ Tin tuyển dụng (JobPosting)
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class JobPostingServiceImpl implements JobPostingService {

    private final JobPostingRepository jobPostingRepository;

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> getAllActiveJobs() {
        return jobPostingRepository.findByStatusOrderByCreatedAtDesc("ACTIVE");
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobResponseDTO> getAllActiveJobDTOs() {
        return getAllActiveJobs().stream()
                .map(JobResponseDTO::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> getLatestJobs() {
        return jobPostingRepository.findTop6ByStatusOrderByCreatedAtDesc("ACTIVE");
    }

    @Override
    @Transactional(readOnly = true)
    public JobPosting getJobById(Long id) {
        return jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng với mã: " + id));
    }

    @Override
    @Transactional(readOnly = true)
    public JobResponseDTO getJobDTOById(Long id) {
        JobPosting job = getJobById(id);
        return JobResponseDTO.fromEntity(job);
    }

    @Override
    @Transactional(readOnly = true)
    public JobPosting getPublicJobById(Long id) {
        JobPosting job = getJobById(id);
        boolean isJobActive = "ACTIVE".equalsIgnoreCase(job.getStatus());
        boolean isEmployerApproved = job.getEmployer() != null
                && "APPROVED".equalsIgnoreCase(job.getEmployer().getStatus());
        if (!isJobActive || !isEmployerApproved) {
            throw new ResourceNotFoundException("Tin tuyển dụng không tồn tại hoặc chưa được công khai với mã: " + id);
        }
        return job;
    }

    @Override
    @Transactional(readOnly = true)
    public JobResponseDTO getPublicJobDTOById(Long id) {
        JobPosting job = getPublicJobById(id);
        return JobResponseDTO.fromEntity(job);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> searchJobs(JobSearchDTO searchDTO) {
        if (searchDTO == null || !searchDTO.hasActiveFilters()) {
            return getAllActiveJobs();
        }
        return searchJobsPaged(searchDTO, Pageable.unpaged()).getContent();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobResponseDTO> searchJobDTOs(JobSearchDTO searchDTO) {
        return searchJobs(searchDTO).stream()
                .map(JobResponseDTO::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobPosting> searchJobsPaged(JobSearchDTO searchDTO, Pageable pageable) {
        if (searchDTO == null) {
            return jobPostingRepository.searchJobsPaged(null, null, null, pageable);
        }

        String keyword = (searchDTO.getKeyword() != null && !searchDTO.getKeyword().trim().isEmpty())
                ? searchDTO.getKeyword().trim() : null;
        Long categoryId = searchDTO.getCategoryId();
        String jobType = (searchDTO.getJobType() != null && !searchDTO.getJobType().trim().isEmpty())
                ? searchDTO.getJobType().trim() : null;
        String level = (searchDTO.getLevel() != null && !searchDTO.getLevel().trim().isEmpty())
                ? searchDTO.getLevel().trim() : null;
        String experience = (searchDTO.getExperience() != null && !searchDTO.getExperience().trim().isEmpty())
                ? searchDTO.getExperience().trim() : null;
        String salary = (searchDTO.getSalary() != null && !searchDTO.getSalary().trim().isEmpty())
                ? searchDTO.getSalary().trim() : null;
        String education = (searchDTO.getEducation() != null && !searchDTO.getEducation().trim().isEmpty())
                ? searchDTO.getEducation().trim() : null;
        String location = (searchDTO.getLocation() != null && !searchDTO.getLocation().trim().isEmpty())
                ? searchDTO.getLocation().trim() : null;

        LocalDateTime postedAfter = null;
        if (searchDTO.getPostedWithin() != null) {
            switch (searchDTO.getPostedWithin().trim()) {
                case "1d" -> postedAfter = LocalDateTime.now().minusDays(1);
                case "3d" -> postedAfter = LocalDateTime.now().minusDays(3);
                case "7d" -> postedAfter = LocalDateTime.now().minusDays(7);
                case "30d" -> postedAfter = LocalDateTime.now().minusDays(30);
                default -> postedAfter = null;
            }
        }

        return jobPostingRepository.searchJobsPagedAdvance(
                keyword, categoryId, jobType, level, experience, salary, education, location, postedAfter, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> getJobsByCategory(Long categoryId) {
        return jobPostingRepository.findByCategoryIdAndStatus(categoryId, "ACTIVE");
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> getJobsByType(String jobType) {
        return jobPostingRepository.findByJobTypeAndStatus(jobType, "ACTIVE");
    }

    @Override
    public JobPosting saveJob(JobPosting jobPosting) {
        return jobPostingRepository.save(jobPosting);
    }

    @Override
    public void deleteJob(Long id) {
        JobPosting job = getJobById(id);
        job.setStatus("CLOSED");
        jobPostingRepository.save(job);
    }

    @Override
    public void incrementViewCount(Long id) {
        jobPostingRepository.findById(id).ifPresent(job -> {
            if ("ACTIVE".equalsIgnoreCase(job.getStatus())
                    && job.getEmployer() != null
                    && "APPROVED".equalsIgnoreCase(job.getEmployer().getStatus())) {
                job.setViewCount((job.getViewCount() != null ? job.getViewCount() : 0) + 1);
                jobPostingRepository.save(job);
            }
        });
    }

    // =========================================================================
    // NGHIỆP VỤ COMPANY ADMIN PORTAL (HÙNG ANH)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> getJobsByEmployerId(Long employerId) {
        return jobPostingRepository.findByEmployerIdOrderByCreatedAtDesc(employerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> getJobsByEmployerIdAndStatus(Long employerId, String status) {
        if (status == null || status.trim().isEmpty() || "ALL".equalsIgnoreCase(status)) {
            return getJobsByEmployerId(employerId);
        }
        return jobPostingRepository.findByEmployerIdAndStatusOrderByCreatedAtDesc(employerId, status.toUpperCase());
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobPosting> searchJobsByEmployer(Long employerId, String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return getJobsByEmployerId(employerId);
        }
        return jobPostingRepository.searchEmployerJobs(employerId, keyword.trim());
    }

    @Override
    @Transactional(readOnly = true)
    public JobPosting getJobByIdAndEmployerId(Long id, Long employerId) {
        return jobPostingRepository.findByIdAndEmployerId(id, employerId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng hoặc bài đăng không thuộc công ty bạn quản lý!"));
    }

    @Override
    public JobPosting toggleJobStatus(Long id, Long employerId) {
        JobPosting job = getJobByIdAndEmployerId(id, employerId);
        String employerStatus = job.getEmployer() != null ? job.getEmployer().getStatus() : null;
        if ("LOCKED".equalsIgnoreCase(employerStatus)) {
            throw new IllegalStateException("Doanh nghiệp đang bị tạm khóa (LOCKED), không thể thay đổi trạng thái tin tuyển dụng!");
        }
        if ("ACTIVE".equalsIgnoreCase(job.getStatus())) {
            job.setStatus("HIDDEN");
            log.info("Company Admin (Employer ID: {}) đã ẩn bài đăng ID: {}", employerId, id);
        } else {
            if (!"APPROVED".equalsIgnoreCase(employerStatus)) {
                throw new IllegalStateException("Doanh nghiệp chưa được Super Admin duyệt (APPROVED), chưa thể kích hoạt hiển thị tin!");
            }
            job.setStatus("ACTIVE");
            log.info("Company Admin (Employer ID: {}) đã kích hoạt hiển thị bài đăng ID: {}", employerId, id);
        }
        return jobPostingRepository.save(job);
    }

    private void validateEmployerCanActivateJob(JobPosting job) {
        String employerStatus = job.getEmployer() != null ? job.getEmployer().getStatus() : null;
        if (!"APPROVED".equalsIgnoreCase(employerStatus)) {
            throw new IllegalStateException("Không thể kích hoạt lại tin tuyển dụng vì doanh nghiệp chưa được duyệt hoặc đang bị khóa!");
        }
    }

    @Override
    public JobPosting extendJobDeadline(Long id, Long employerId, int additionalDays) {
        JobPosting job = getJobByIdAndEmployerId(id, employerId);
        LocalDate baseDate = (job.getDeadline() != null && job.getDeadline().isAfter(LocalDate.now()))
                ? job.getDeadline()
                : LocalDate.now();
        LocalDate newDeadline = baseDate.plusDays(additionalDays);
        job.setDeadline(newDeadline);
        if ("EXPIRED".equalsIgnoreCase(job.getStatus()) || "CLOSED".equalsIgnoreCase(job.getStatus())) {
            validateEmployerCanActivateJob(job);
            job.setStatus("ACTIVE");
        }
        log.info("Company Admin (Employer ID: {}) đã gia hạn bài đăng ID: {} thêm {} ngày (hạn mới: {})",
                employerId, id, additionalDays, newDeadline);
        return jobPostingRepository.save(job);
    }

    @Override
    public JobPosting extendJobDeadline(Long id, Long employerId, LocalDate newDeadline) {
        JobPosting job = getJobByIdAndEmployerId(id, employerId);
        job.setDeadline(newDeadline);
        if ("EXPIRED".equalsIgnoreCase(job.getStatus()) || "CLOSED".equalsIgnoreCase(job.getStatus())) {
            validateEmployerCanActivateJob(job);
            job.setStatus("ACTIVE");
        }
        log.info("Company Admin (Employer ID: {}) đã gia hạn bài đăng ID: {} đến ngày: {}",
                employerId, id, newDeadline);
        return jobPostingRepository.save(job);
    }

    @Override
    public void deleteJobByEmployer(Long id, Long employerId) {
        JobPosting job = getJobByIdAndEmployerId(id, employerId);
        job.setStatus("CLOSED");
        jobPostingRepository.save(job);
        log.info("Company Admin (Employer ID: {}) đã đóng/xóa bài đăng ID: {}", employerId, id);
    }

    @Override
    @Transactional(readOnly = true)
    public long countJobsByEmployer(Long employerId) {
        return jobPostingRepository.countByEmployerId(employerId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countJobsByEmployerAndStatus(Long employerId, String status) {
        return jobPostingRepository.countByEmployerIdAndStatus(employerId, status);
    }

    @Override
    @Transactional(readOnly = true)
    public long getTotalViewsByEmployer(Long employerId) {
        return jobPostingRepository.findByEmployerId(employerId).stream()
                .mapToLong(j -> j.getViewCount() != null ? j.getViewCount() : 0L)
                .sum();
    }
}
