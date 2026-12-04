package com.uniwork.config;

import com.uniwork.entity.Employer;
import com.uniwork.entity.JobCategory;
import com.uniwork.entity.Role;
import com.uniwork.entity.ServicePackage;
import com.uniwork.entity.User;
import com.uniwork.repository.EmployerRepository;
import com.uniwork.repository.JobCategoryRepository;
import com.uniwork.repository.ServicePackageRepository;
import com.uniwork.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.List;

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
    private final EmployerRepository employerRepository;
    private final JobCategoryRepository jobCategoryRepository;
    private final ServicePackageRepository servicePackageRepository;

    private record SeedCompany(
            String username,
            String repName,
            String email,
            String phone,
            String companyName,
            String address,
            String website,
            String description,
            String status,
            int daysAgo) {
    }

    private record SeedStudent(
            String username,
            String fullName,
            String email,
            String phone,
            boolean active,
            int daysAgo) {
    }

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

        seedServicePackages();

        seedSampleCompanies();
        seedSampleStudents();

        log.info("Khởi tạo dữ liệu nền tối thiểu UniWork hoàn tất.");
    }

    private void seedServicePackages() {
        List<ServicePackage> existing = servicePackageRepository.findAll();
        boolean hasBasic = existing.stream().anyMatch(p -> "Gói Basic".equalsIgnoreCase(p.getName()));
        boolean hasPremium = existing.stream().anyMatch(p -> "Gói Premium".equalsIgnoreCase(p.getName()));
        boolean hasUltra = existing.stream().anyMatch(p -> "Gói Ultra".equalsIgnoreCase(p.getName()));

        for (ServicePackage pkg : existing) {
            if ("Gói Khởi Đầu".equalsIgnoreCase(pkg.getName()) && !hasBasic) {
                pkg.setName("Gói Basic");
                servicePackageRepository.save(pkg);
                hasBasic = true;
            } else if ("Gói Tăng Tốc".equalsIgnoreCase(pkg.getName()) && !hasPremium) {
                pkg.setName("Gói Premium");
                servicePackageRepository.save(pkg);
                hasPremium = true;
            }
        }

        if (!hasBasic) {
            servicePackageRepository.save(ServicePackage.builder()
                    .name("Gói Basic")
                    .description("Phù hợp quán cafe, cửa hàng nhỏ bắt đầu tuyển sinh viên part-time tại Cần Thơ")
                    .price(199000L)
                    .jobQuota(3)
                    .durationDays(30)
                    .active(true)
                    .build());
        }
        if (!hasPremium) {
            servicePackageRepository.save(ServicePackage.builder()
                    .name("Gói Premium")
                    .description("Lựa chọn tối ưu cho doanh nghiệp tuyển nhiều vị trí part-time & thực tập sinh")
                    .price(499000L)
                    .jobQuota(10)
                    .durationDays(60)
                    .active(true)
                    .build());
        }
        if (!hasUltra) {
            servicePackageRepository.save(ServicePackage.builder()
                    .name("Gói Ultra")
                    .description("Dành cho chuỗi cửa hàng và doanh nghiệp lớn tuyển dụng liên tục quy mô cao")
                    .price(999000L)
                    .jobQuota(30)
                    .durationDays(90)
                    .active(true)
                    .build());
        }
    }

    private void seedSampleCompanies() {
        if (userRepository.existsByUsername("emp_ct_01")) {
            return;
        }

        List<SeedCompany> companies = List.of(
                new SeedCompany("emp_ct_01", "Nguyễn Hoàng Minh", "hr@highlandscantho.vn", "02923811001",
                        "Highlands Coffee Bến Ninh Kiều", "Số 2 Hai Bà Trưng, P. Tân An, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://highlandscoffee.com.vn", "Chuỗi cà phê tuyển nhân viên pha chế & phục vụ ca xoay cho sinh viên.", "APPROVED", 95),
                new SeedCompany("emp_ct_02", "Trần Thị Ngọc Lan", "tuyendung@katinninhkieu.vn", "02923811002",
                        "Katinat Cần Thơ", "Số 45 Hòa Bình, P. Tân An, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://katinat.vn", "Không gian cà phê trẻ trung, hỗ trợ đăng ký ca theo lịch học đại học.", "APPROVED", 88),
                new SeedCompany("emp_ct_03", "Lê Quốc Bảo", "hr@phuclong304.vn", "02923811003",
                        "Phúc Long Coffee & Tea 30/4", "Số 118 Đường 30/4, P. An Phú, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://phuclong.com.vn", "Tuyển dụng barista và thu ngân bán thời gian khu vực trung tâm Cần Thơ.", "APPROVED", 82),
                new SeedCompany("emp_ct_04", "Phạm Gia Huy", "jobs@fptsoftwarect.vn", "02923811004",
                        "FPT Software Cần Thơ", "Khu Công Nghệ Phần Mềm, P. An Bình, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://fptsoftware.com", "Tiếp nhận thực tập sinh CNTT, Java, Web, QA có hỗ trợ phụ cấp thực tập.", "APPROVED", 76),
                new SeedCompany("emp_ct_05", "Võ Thanh Thảo", "hr@fahasacantho.vn", "02923811005",
                        "Nhà Sách Fahasa Cần Thơ", "Số 103 Đường 30/4, P. Xuân Khánh, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://fahasa.com", "Hệ thống nhà sách cần sinh viên trực quầy sách, văn phòng phẩm ca chiều tối.", "APPROVED", 70),
                new SeedCompany("emp_ct_06", "Đặng Minh Khoa", "careers@vinmartcantho.vn", "02923811006",
                        "WinMart+ Ninh Kiều", "Số 220 Nguyễn Văn Cừ, P. An Hòa, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://winmart.vn", "Cửa hàng tiện lợi tuyển thu ngân, kiểm kho ca linh hoạt gần ĐH Cần Thơ.", "APPROVED", 64),
                new SeedCompany("emp_ct_07", "Huỳnh Thị Kim Ngân", "hr@ilacantho.vn", "02923811007",
                        "Trung Tâm Anh Ngữ ILA Cần Thơ", "Số 12 Nguyễn Trãi, P. Cái Khế, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://ila.edu.vn", "Tuyển trợ giảng tiếng Anh bán thời gian và cộng tác viên tư vấn học viên.", "APPROVED", 58),
                new SeedCompany("emp_ct_08", "Bùi Tấn Phát", "hr@lottecinema-ct.vn", "02923811008",
                        "Lotte Cinema Cần Thơ", "Tầng 3 TTTM Sense City, P. Tân An, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://lottecinemavn.com", "Rạp chiếu phim tuyển nhân viên soát vé, quầy bắp nước ca tối và cuối tuần.", "APPROVED", 51),
                new SeedCompany("emp_ct_09", "Ngô Phương Anh", "tuyendung@yodycantho.vn", "02923811009",
                        "YODY Thời Trang Cần Thơ", "Số 168 Mậu Thân, P. An Nghiệp, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://yody.vn", "Thương hiệu thời trang tuyển nhân viên bán hàng & tư vấn phối đồ part-time.", "APPROVED", 45),
                new SeedCompany("emp_ct_10", "Dương Quốc Việt", "hr@mekongtech.vn", "02923811010",
                        "Mekong Software Solutions", "Khu Đô Thị Nam Cần Thơ, P. Hưng Thạnh, Q. Cái Răng, TP. Cần Thơ",
                        "https://mekongtech.vn", "Công ty phần mềm địa phương tuyển thực tập sinh Frontend & Backend.", "APPROVED", 39),
                new SeedCompany("emp_ct_11", "Tô Mỹ Duyên", "hr@gongchacantho.vn", "02923811011",
                        "Trà Sữa Gong Cha Cái Răng", "Số 54 Phạm Hùng, P. Lê Bình, Q. Cái Răng, TP. Cần Thơ",
                        "https://gongcha.com.vn", "Cửa hàng trà sữa cần nhân viên pha chế, phục vụ thân thiện cho sinh viên.", "APPROVED", 33),
                new SeedCompany("emp_ct_12", "Nguyễn Thành Đạt", "hr@viettelpostct.vn", "02923811012",
                        "Kho Vận Mekong Express", "Số 88 Cách Mạng Tháng Tám, P. An Thới, Q. Bình Thủy, TP. Cần Thơ",
                        "https://mekongexpress.vn", "Đơn vị giao nhận tuyển cộng tác viên phân loại đơn hàng theo ca sáng/chiều.", "APPROVED", 27),
                new SeedCompany("emp_ct_13", "Lý Thảo Vy", "hr@giasutaydo.vn", "02923811013",
                        "Trung Tâm Gia Sư Tây Đô", "Số 32 Trần Văn Hoài, P. Xuân Khánh, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://giasutaydo.vn", "Kết nối sinh viên giỏi dạy kèm Toán, Lý, Hóa, Tiếng Anh tại Cần Thơ.", "APPROVED", 21),
                new SeedCompany("emp_ct_14", "Trịnh Hữu Nghĩa", "hr@hasakicantho.vn", "02923811014",
                        "Hasaki Beauty & Clinic Cần Thơ", "Số 195 Đường 3/2, P. Hưng Lợi, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://hasaki.vn", "Chuỗi cửa hàng mỹ phẩm tuyển nhân viên tư vấn và thu ngân ca linh hoạt.", "APPROVED", 15),
                new SeedCompany("emp_ct_15", "Phan Minh Tuấn", "contact@tiembakeryct.vn", "02923811015",
                        "Tiệm Bánh Bông Lan Cần Thơ", "Số 14 Võ Văn Kiệt, P. An Hòa, Q. Bình Thủy, TP. Cần Thơ",
                        "https://tiembakeryct.vn", "Tiệm bánh thủ công tuyển phụ bán hàng và đóng gói đơn online.", "PENDING", 5),
                new SeedCompany("emp_ct_16", "Lâm Ngọc Hân", "hr@studioanhcantho.vn", "02923811016",
                        "TayDo Media & Studio", "Số 79 Trần Hoàng Na, P. Hưng Lợi, Q. Ninh Kiều, TP. Cần Thơ",
                        "https://taydomedia.vn", "Studio chụp ảnh & quay dựng video cần cộng tác viên chỉnh sửa ảnh cơ bản.", "PENDING", 4),
                new SeedCompany("emp_ct_17", "Mai Văn Khải", "hr@nongsanphongdien.vn", "02923811017",
                        "Nông Sản Sạch Phong Điền", "Đường Tỉnh 923, TT. Phong Điền, H. Phong Điền, TP. Cần Thơ",
                        "https://nongsanphongdien.vn", "Cửa hàng đặc sản miền Tây tuyển nhân viên livestream bán hàng buổi tối.", "PENDING", 2),
                new SeedCompany("emp_ct_18", "Đỗ Hoàng Yến", "hr@coffeeomon.vn", "02923811018",
                        "Ô Môn Acoustic Coffee", "Số 212 Trần Hưng Đạo, P. Châu Văn Liêm, Q. Ô Môn, TP. Cần Thơ",
                        "https://omoncoffee.vn", "Quán cà phê acoustic tuyển phục vụ buổi tối và cuối tuần.", "PENDING", 1),
                new SeedCompany("emp_ct_19", "Vũ Tiến Dũng", "hr@datnennhanhct.vn", "02923811019",
                        "Công Ty Môi Giới Ánh Dương", "Số 19 Quang Trung, P. Hưng Phú, Q. Cái Răng, TP. Cần Thơ",
                        "https://anhduongct.vn", "Đơn vị tạm khóa do tin đăng không rõ mức lương cam kết cho sinh viên.", "LOCKED", 40),
                new SeedCompany("emp_ct_20", "Kiều Văn Lợi", "hr@viecnhanh247.vn", "02923811020",
                        "Dịch Vụ Việc Nhanh 247", "Khu Vực Phụng Thạnh, P. Thốt Nốt, Q. Thốt Nốt, TP. Cần Thơ",
                        "https://viecnhanh247.vn", "Tài khoản bị khóa vì vi phạm quy định thu phí đặt cọc hồ sơ ứng viên.", "LOCKED", 30)
        );

        for (SeedCompany item : companies) {
            if (userRepository.existsByUsername(item.username()) || userRepository.existsByEmail(item.email())) {
                continue;
            }
            boolean isAccountActive = !"LOCKED".equalsIgnoreCase(item.status());
            User savedUser = userRepository.save(User.builder()
                    .username(item.username())
                    .password("123456")
                    .fullName(item.repName())
                    .email(item.email())
                    .phone(item.phone())
                    .role(Role.COMPANY_ADMIN)
                    .active(isAccountActive)
                    .createdAt(LocalDateTime.now().minusDays(item.daysAgo()))
                    .build());

            Employer savedEmployer = employerRepository.save(Employer.builder()
                    .companyName(item.companyName())
                    .address(item.address())
                    .website(item.website())
                    .contactEmail(item.email())
                    .contactPhone(item.phone())
                    .description(item.description())
                    .status(item.status())
                    .user(savedUser)
                    .build());

            savedUser.setCompany(savedEmployer);
            userRepository.save(savedUser);
        }
    }

    private void seedSampleStudents() {
        if (userRepository.existsByUsername("sv_ct_01")) {
            return;
        }

        List<SeedStudent> students = List.of(
                new SeedStudent("sv_ct_01", "Nguyễn Minh Khôi", "khoi.nm@student.ctu.edu.vn", "0939100001", true, 1),
                new SeedStudent("sv_ct_02", "Trần Ngọc Bảo Trâm", "tram.tnb@fpt.edu.vn", "0939100002", true, 2),
                new SeedStudent("sv_ct_03", "Lê Hoàng Phúc", "phuc.lh@student.ctu.edu.vn", "0939100003", true, 3),
                new SeedStudent("sv_ct_04", "Phạm Thảo Nhi", "nhi.pt@nctu.edu.vn", "0939100004", true, 4),
                new SeedStudent("sv_ct_05", "Võ Tuấn Kiệt", "kiet.vt@fpt.edu.vn", "0939100005", true, 5),
                new SeedStudent("sv_ct_06", "Đặng Quỳnh Anh", "anh.dq@student.ctu.edu.vn", "0939100006", true, 6),
                new SeedStudent("sv_ct_07", "Huỳnh Nhật Hào", "hao.hn@fpt.edu.vn", "0939100007", true, 10),
                new SeedStudent("sv_ct_08", "Bùi Khánh Linh", "linh.bk@nctu.edu.vn", "0939100008", true, 16),
                new SeedStudent("sv_ct_09", "Ngô Đức Mạnh", "manh.nd@student.ctu.edu.vn", "0939100009", true, 22),
                new SeedStudent("sv_ct_10", "Dương Mỹ Tiên", "tien.dm@fpt.edu.vn", "0939100010", true, 31),
                new SeedStudent("sv_ct_11", "Tô Gia Thịnh", "thinh.tg@student.ctu.edu.vn", "0939100011", true, 40),
                new SeedStudent("sv_ct_12", "Nguyễn Phương Thảo", "thao.np@nctu.edu.vn", "0939100012", true, 48),
                new SeedStudent("sv_ct_13", "Lý Thành Trung", "trung.lt@fpt.edu.vn", "0939100013", true, 56),
                new SeedStudent("sv_ct_14", "Trịnh Bảo Ngọc", "ngoc.tb@student.ctu.edu.vn", "0939100014", true, 65),
                new SeedStudent("sv_ct_15", "Phan Hữu Tài", "tai.ph@nctu.edu.vn", "0939100015", true, 75),
                new SeedStudent("sv_ct_16", "Lâm Thu Hà", "ha.lt@fpt.edu.vn", null, true, 85),
                new SeedStudent("sv_ct_17", "Mai Chí Vỹ", "vy.mc@student.ctu.edu.vn", null, true, 96),
                new SeedStudent("sv_ct_18", "Đỗ Ngọc Hân", "han.dn@nctu.edu.vn", "0939100018", true, 110),
                new SeedStudent("sv_ct_19", "Vũ Quốc Anh", "anh.vq@fpt.edu.vn", "0939100019", false, 125),
                new SeedStudent("sv_ct_20", "Kiều Thanh Tâm", "tam.kt@student.ctu.edu.vn", "0939100020", false, 140)
        );

        for (SeedStudent item : students) {
            if (userRepository.existsByUsername(item.username()) || userRepository.existsByEmail(item.email())) {
                continue;
            }
            userRepository.save(User.builder()
                    .username(item.username())
                    .password("123456")
                    .fullName(item.fullName())
                    .email(item.email())
                    .phone(item.phone())
                    .role(Role.STUDENT)
                    .active(item.active())
                    .createdAt(LocalDateTime.now().minusDays(item.daysAgo()))
                    .build());
        }
    }
}
