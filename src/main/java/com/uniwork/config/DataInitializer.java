package com.uniwork.config;

import com.uniwork.entity.JobCategory;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.JobCategoryRepository;
import com.uniwork.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;

/**
 * Khởi tạo dữ liệu hệ thống tối thiểu khi cơ sở dữ liệu trống:
 * - 4 danh mục ngành nghề cơ bản cho bộ lọc và form đăng tin tuyển dụng.
 * - Tài khoản quản trị hệ thống (superadmin).
 * Không khởi tạo người dùng, doanh nghiệp, tin tuyển dụng hay đánh giá ảo.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final JobCategoryRepository jobCategoryRepository;

    @Override
    public void run(String... args) {
        log.info("Kiểm tra dữ liệu nền tối thiểu cho hệ thống UniWork...");

        if (jobCategoryRepository.count() == 0) {
            jobCategoryRepository.save(JobCategory.builder()
                    .name("Phục Vụ & Pha Chế Cà Phê / Trà Sữa")
                    .code("CAFE_BARISTA")
                    .icon("bi-cup-hot")
                    .description("Việc làm thêm ca sáng/chiều/tối linh hoạt theo lịch học sinh viên")
                    .active(true)
                    .build());

            jobCategoryRepository.save(JobCategory.builder()
                    .name("Thực Tập Sinh CNTT & Kỹ Thuật (Internship)")
                    .code("TECH_INTERNSHIP")
                    .icon("bi-laptop")
                    .description("Cơ hội thực tập dành cho sinh viên khối ngành công nghệ và kỹ thuật")
                    .active(true)
                    .build());

            jobCategoryRepository.save(JobCategory.builder()
                    .name("Bán Hàng & Thu Ngân Siêu Thị / Shop")
                    .code("RETAIL")
                    .icon("bi-bag-check")
                    .description("Việc làm bán hàng, thu ngân, chăm sóc khách hàng tại cửa hàng và siêu thị")
                    .active(true)
                    .build());

            jobCategoryRepository.save(JobCategory.builder()
                    .name("Gia Sư & Trợ Giảng Trung Tâm")
                    .code("TUTOR")
                    .icon("bi-book")
                    .description("Công việc trợ giảng, gia sư theo buổi phù hợp với lịch học sinh viên")
                    .active(true)
                    .build());
        }

        if (userRepository.findByUsername("superadmin").isEmpty()) {
            userRepository.save(User.builder()
                    .username("superadmin")
                    .password("123456")
                    .fullName("Quản Trị Viên Hệ Thống")
                    .email("superadmin@uniwork.edu.vn")
                    .phone("0912345678")
                    .role(Role.SUPER_ADMIN)
                    .active(true)
                    .build());
        }

        log.info("Khởi tạo dữ liệu nền tối thiểu UniWork hoàn tất.");
    }
}
