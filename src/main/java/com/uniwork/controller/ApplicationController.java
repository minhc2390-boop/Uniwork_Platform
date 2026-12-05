package com.uniwork.controller;

import com.uniwork.dto.JobApplicationDTO;
import com.uniwork.dto.NotificationDTO;
import com.uniwork.entity.JobPosting;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.service.JobApplicationService;
import com.uniwork.service.JobPostingService;
import com.uniwork.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Controller Luồng Sinh Viên Nộp Đơn Ứng Tuyển
 * Tích hợp gửi thông báo thời gian thực (SSE) đến Nhà tuyển dụng
 * @author VY - Company Admin Portal (Phần Tuyển dụng & Quản lý ứng viên)
 * @author Cao Trần Duy Minh - PC11166 (Tích hợp Real-time Notifications)
 */
@Controller
@RequestMapping("/jobs")
@RequiredArgsConstructor
@Slf4j
public class ApplicationController {

    private static final Set<String> ALLOWED_CV_EXTENSIONS = Set.of(".pdf", ".doc", ".docx");

    private final JobApplicationService jobApplicationService;
    private final JobPostingService jobPostingService;
    private final NotificationService notificationService;

    @Value("${uniwork.upload-dir:uploads}")
    private String uploadDirectory = "uploads";

    /**
     * Sinh viên nộp đơn ứng tuyển vào bài đăng
     * POST /jobs/{jobId}/apply
     */
    @PostMapping("/{jobId}/apply")
    public String applyForJob(@PathVariable("jobId") Long jobId,
                              @RequestParam(value = "coverLetter", required = false) String coverLetter,
                              @RequestParam(value = "studentScheduleNotes", required = false) String studentScheduleNotes,
                              @RequestParam(value = "cvUrl", required = false) String cvUrl,
                              @RequestParam(value = "cvFile", required = false) MultipartFile cvFile,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {

        // 1. Kiểm tra đăng nhập
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null) {
            redirectAttributes.addFlashAttribute("error",
                    "Vui lòng đăng nhập để nộp hồ sơ ứng tuyển!");
            return "redirect:/login";
        }

        // 2. Kiểm tra role phải là STUDENT
        if (currentUser.getRole() != Role.STUDENT) {
            redirectAttributes.addFlashAttribute("error",
                    "Chỉ tài khoản sinh viên mới có thể nộp hồ sơ ứng tuyển!");
            return "redirect:/jobs/" + jobId;
        }

        // 3. Kiểm tra đã nộp chưa
        if (jobApplicationService.hasApplied(currentUser.getId(), jobId)) {
            redirectAttributes.addFlashAttribute("error",
                    "Bạn đã nộp hồ sơ ứng tuyển cho công việc này rồi! Vui lòng chờ phản hồi từ nhà tuyển dụng.");
            return "redirect:/jobs/" + jobId;
        }

        // 4. Tạo DTO và lưu đơn ứng tuyển
        Path uploadedCvPath = null;
        try {
            // Kiểm tra ở backend vì thuộc tính accept trên input có thể bị bỏ qua.
            if (cvFile != null && !cvFile.isEmpty()) {
                String originalFilename = cvFile.getOriginalFilename();
                String ext = getFileExtension(originalFilename);
                if (!ALLOWED_CV_EXTENSIONS.contains(ext)) {
                    redirectAttributes.addFlashAttribute("error",
                            "Tệp CV không hợp lệ. Vui lòng chọn tệp .pdf, .doc hoặc .docx.");
                    return "redirect:/jobs/" + jobId;
                }

                try {
                    Path uploadPath = Paths.get(uploadDirectory, "cv").toAbsolutePath().normalize();
                    Files.createDirectories(uploadPath);
                    String safeName = UUID.randomUUID() + ext;
                    Path targetLocation = uploadPath.resolve(safeName);
                    uploadedCvPath = targetLocation;
                    try (var inputStream = cvFile.getInputStream()) {
                        Files.copy(inputStream, targetLocation, StandardCopyOption.REPLACE_EXISTING);
                    }
                    cvUrl = "/uploads/cv/" + safeName;
                    log.info("Đã lưu tệp CV tải lên của sinh viên '{}' thành công: {}", currentUser.getUsername(), cvUrl);
                } catch (Exception ex) {
                    removeUploadedCvOnFailure(uploadedCvPath, jobId);
                    log.error("Lỗi khi lưu tệp CV tải lên của sinh viên '{}'.", currentUser.getUsername(), ex);
                    redirectAttributes.addFlashAttribute("error",
                            "Không thể lưu tệp CV. Đơn ứng tuyển chưa được gửi; vui lòng thử lại.");
                    return "redirect:/jobs/" + jobId;
                }
            }

            JobApplicationDTO dto = new JobApplicationDTO();
            dto.setJobPostingId(jobId);
            dto.setStudentId(currentUser.getId());
            dto.setCoverLetter(coverLetter != null ? coverLetter.trim() : "");
            dto.setStudentScheduleNotes(studentScheduleNotes != null ? studentScheduleNotes.trim() : "");
            dto.setCvUrl(cvUrl != null ? cvUrl.trim() : "");

            try {
                jobApplicationService.applyForJob(dto);
            } catch (Exception ex) {
                removeUploadedCvOnFailure(uploadedCvPath, jobId);
                throw ex;
            }

            log.info("Sinh viên '{}' (ID: {}) đã nộp đơn ứng tuyển vào bài đăng ID: {}",
                    currentUser.getUsername(), currentUser.getId(), jobId);

            // 5. Gửi thông báo thời gian thực đến Nhà tuyển dụng sở hữu tin
            try {
                JobPosting job = jobPostingService.getJobById(jobId);
                if (job != null && job.getEmployer() != null && job.getEmployer().getUser() != null) {
                    String employerUsername = job.getEmployer().getUser().getUsername();
                    String studentName = currentUser.getFullName() != null ? currentUser.getFullName() : currentUser.getUsername();
                    NotificationDTO notif = NotificationDTO.builder()
                            .id(UUID.randomUUID().toString())
                            .title("Có hồ sơ ứng tuyển mới!")
                            .message("Sinh viên " + studentName + " vừa nộp đơn ứng tuyển cho bài: " + job.getTitle())
                            .type("success")
                            .targetUrl("/employer/applications")
                            .createdAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm - dd/MM/yyyy")))
                            .unread(true)
                            .build();
                    notificationService.sendToUser(employerUsername, notif);
                }
            } catch (Exception ex) {
                log.warn("Không thể gửi thông báo Realtime cho Nhà tuyển dụng: {}", ex.getMessage());
            }

            redirectAttributes.addFlashAttribute("success",
                    "Đã nộp hồ sơ ứng tuyển thành công! Nhà tuyển dụng sẽ liên hệ với bạn sớm nhất.");

        } catch (IllegalStateException e) {
            log.warn("Không thể nhận đơn ứng tuyển của sinh viên '{}' cho bài ID {}: {}",
                    currentUser.getUsername(), jobId, e.getMessage());
            redirectAttributes.addFlashAttribute("error", e.getMessage());

        } catch (Exception e) {
            log.error("Lỗi khi sinh viên '{}' nộp đơn ứng tuyển bài ID: {}: {}",
                    currentUser.getUsername(), jobId, e.getMessage());
            redirectAttributes.addFlashAttribute("error",
                    "Có lỗi xảy ra khi nộp hồ sơ. Vui lòng thử lại!");
        }

        return "redirect:/jobs/" + jobId;
    }

    private static String getFileExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return "";
        }

        int lastSeparator = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        int lastDot = filename.lastIndexOf('.');
        if (lastDot <= lastSeparator) {
            return "";
        }
        return filename.substring(lastDot).toLowerCase(Locale.ROOT);
    }

    private void removeUploadedCvOnFailure(Path uploadedCvPath, Long jobId) {
        if (uploadedCvPath == null) {
            return;
        }
        try {
            Files.deleteIfExists(uploadedCvPath);
        } catch (IOException ex) {
            log.warn("Không thể dọn tệp CV tạm sau khi đơn ứng tuyển bài ID {} thất bại: {}",
                    jobId, ex.getMessage());
        }
    }
}
