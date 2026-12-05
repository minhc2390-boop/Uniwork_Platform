package com.uniwork.service.impl;

import com.uniwork.entity.PasswordResetOtp;
import com.uniwork.entity.User;
import com.uniwork.repository.PasswordResetOtpRepository;
import com.uniwork.repository.UserRepository;
import com.uniwork.service.PasswordResetService;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;

@Service
@Slf4j
public class PasswordResetServiceImpl implements PasswordResetService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern OTP_PATTERN = Pattern.compile("^\\d{6}$");
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy");

    private final UserRepository userRepository;
    private final PasswordResetOtpRepository otpRepository;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final Clock clock;

    @Autowired
    public PasswordResetServiceImpl(UserRepository userRepository,
                                    PasswordResetOtpRepository otpRepository,
                                    ObjectProvider<JavaMailSender> mailSenderProvider) {
        this(userRepository, otpRepository, mailSenderProvider, Clock.systemDefaultZone());
    }

    public PasswordResetServiceImpl(UserRepository userRepository,
                                    PasswordResetOtpRepository otpRepository,
                                    ObjectProvider<JavaMailSender> mailSenderProvider,
                                    Clock clock) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.mailSenderProvider = mailSenderProvider;
        this.clock = clock != null ? clock : Clock.systemDefaultZone();
    }

    @Override
    @Transactional
    public void sendPasswordResetOtp(String email) {
        String normalizedEmail = normalizeAndValidateEmail(email);
        User user = findActiveUserByEmail(normalizedEmail);
        LocalDateTime now = LocalDateTime.now(clock);

        List<PasswordResetOtp> activeOtps = otpRepository.findByUserAndUsedFalse(user);
        if (!activeOtps.isEmpty()) {
            for (PasswordResetOtp existing : activeOtps) {
                existing.setUsed(true);
                existing.setUsedAt(now);
            }
            otpRepository.saveAll(activeOtps);
        }

        String otpCode = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        LocalDateTime expiresAt = now.plusMinutes(OTP_EXPIRY_MINUTES);

        PasswordResetOtp otpEntity = PasswordResetOtp.builder()
                .user(user)
                .email(user.getEmail())
                .otpCode(otpCode)
                .createdAt(now)
                .expiresAt(expiresAt)
                .used(false)
                .attempts(0)
                .build();
        otpRepository.save(otpEntity);

        dispatchOtpEmail(user, otpCode, expiresAt);
        log.info("Đã tạo và gửi mã OTP đặt lại mật khẩu cho email={}", user.getEmail());
    }

    @Override
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public void verifyOtpAndResetPassword(String email, String otpCode, String newPassword) {
        String normalizedEmail = normalizeAndValidateEmail(email);
        String normalizedOtp = otpCode == null ? "" : otpCode.trim();
        if (!OTP_PATTERN.matcher(normalizedOtp).matches()) {
            throw new IllegalArgumentException("Mã OTP phải gồm đúng 6 chữ số!");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 6 ký tự!");
        }

        User user = findActiveUserByEmail(normalizedEmail);
        PasswordResetOtp otpEntity = otpRepository.findTopByUserAndUsedFalseOrderByCreatedAtDesc(user)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không có mã OTP hợp lệ. Vui lòng nhấn gửi lại mã xác nhận!"));

        LocalDateTime now = LocalDateTime.now(clock);
        if (now.isAfter(otpEntity.getExpiresAt())) {
            otpEntity.setUsed(true);
            otpEntity.setUsedAt(now);
            otpRepository.save(otpEntity);
            throw new IllegalArgumentException("Mã OTP đã hết hạn sau 5 phút. Vui lòng yêu cầu gửi lại mã mới!");
        }

        boolean matched = MessageDigest.isEqual(
                otpEntity.getOtpCode().getBytes(StandardCharsets.UTF_8),
                normalizedOtp.getBytes(StandardCharsets.UTF_8));
        if (!matched) {
            int nextAttempts = (otpEntity.getAttempts() == null ? 0 : otpEntity.getAttempts()) + 1;
            otpEntity.setAttempts(nextAttempts);
            if (nextAttempts >= MAX_OTP_ATTEMPTS) {
                otpEntity.setUsed(true);
                otpEntity.setUsedAt(now);
                otpRepository.save(otpEntity);
                throw new IllegalArgumentException("Bạn đã nhập sai mã OTP quá " + MAX_OTP_ATTEMPTS
                        + " lần. Vui lòng yêu cầu gửi lại mã mới!");
            }
            otpRepository.save(otpEntity);
            throw new IllegalArgumentException(
                    "Mã OTP không chính xác! Còn " + (MAX_OTP_ATTEMPTS - nextAttempts) + " lần thử.");
        }

        otpEntity.setUsed(true);
        otpEntity.setUsedAt(now);
        otpRepository.save(otpEntity);

        user.setPassword(newPassword);
        userRepository.save(user);
        log.info("Đặt lại mật khẩu bằng OTP thành công cho email={}", user.getEmail());
    }

    @Override
    @Transactional(readOnly = true)
    public long getRemainingOtpSeconds(String email) {
        if (email == null || email.isBlank()) {
            return 0L;
        }
        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        if (user == null || Boolean.FALSE.equals(user.getActive())) {
            return 0L;
        }
        PasswordResetOtp latestOtp = otpRepository.findTopByUserAndUsedFalseOrderByCreatedAtDesc(user).orElse(null);
        if (latestOtp == null) {
            return 0L;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (now.isAfter(latestOtp.getExpiresAt())) {
            return 0L;
        }
        long seconds = Duration.between(now, latestOtp.getExpiresAt()).getSeconds();
        return Math.min(OTP_EXPIRY_MINUTES * 60L, Math.max(0L, seconds));
    }

    private String normalizeAndValidateEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập email tài khoản đã đăng ký!");
        }
        String normalized = email.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Định dạng email không hợp lệ!");
        }
        return normalized;
    }

    private User findActiveUserByEmail(String normalizedEmail) {
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy tài khoản nào được đăng ký với email này!"));
        if (Boolean.FALSE.equals(user.getActive())) {
            throw new IllegalArgumentException("Tài khoản của bạn đang bị tạm khóa. Vui lòng liên hệ Quản trị viên!");
        }
        return user;
    }

    private void dispatchOtpEmail(User user, String otpCode, LocalDateTime expiresAt) {
        JavaMailSender mailSender = mailSenderProvider != null ? mailSenderProvider.getIfAvailable() : null;
        if (mailSender == null) {
            throw new IllegalStateException(
                    "Chức năng gửi email chưa sẵn sàng (không tìm thấy JavaMailSender).");
        }

        String fromAddress = "no-reply@uniwork.edu.vn";
        if (mailSender instanceof JavaMailSenderImpl impl) {
            String host = impl.getHost();
            boolean authEnabled = Boolean.parseBoolean(
                    String.valueOf(impl.getJavaMailProperties().getOrDefault("mail.smtp.auth", "true")));
            if (isBlank(host) || (authEnabled && (isBlank(impl.getUsername()) || isBlank(impl.getPassword())))) {
                throw new IllegalStateException(
                        "Hệ thống chưa cấu hình email gửi OTP (UNIWORK_MAIL_USERNAME / UNIWORK_MAIL_PASSWORD đang trống trong application.properties)!");
            }
            if (!isBlank(impl.getUsername())) {
                fromAddress = impl.getUsername().trim();
            }
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            if (mimeMessage == null) {
                mimeMessage = new MimeMessage((Session) null);
            }
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromAddress, "UniWork Support");
            helper.setTo(user.getEmail());
            helper.setSubject("[UniWork] Mã xác nhận OTP đặt lại mật khẩu (" + otpCode + ")");
            helper.setText(buildPlainTextBody(user, otpCode, expiresAt), buildHtmlBody(user, otpCode, expiresAt));
            mailSender.send(mimeMessage);
        } catch (MessagingException | MailException | UnsupportedEncodingException ex) {
            log.error("Không thể gửi email OTP tới {}: {}", user.getEmail(), ex.getMessage());
            throw new IllegalStateException(
                    "Không thể gửi email chứa mã OTP lúc này. Vui lòng kiểm tra cấu hình SMTP hoặc thử lại sau!", ex);
        }
    }

    private String buildPlainTextBody(User user, String otpCode, LocalDateTime expiresAt) {
        String displayName = !isBlank(user.getFullName()) ? user.getFullName().trim() : user.getUsername();
        return "Xin chào " + displayName + ",\n\n"
                + "Bạn vừa yêu cầu đặt lại mật khẩu tài khoản UniWork.\n"
                + "Mã xác nhận OTP 6 số của bạn là: " + otpCode + "\n"
                + "Mã có hiệu lực trong " + OTP_EXPIRY_MINUTES + " phút (đến "
                + TIME_FORMATTER.format(expiresAt) + ").\n\n"
                + "Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này.\n"
                + "Trân trọng,\nĐội ngũ UniWork";
    }

    private String buildHtmlBody(User user, String otpCode, LocalDateTime expiresAt) {
        String safeName = HtmlUtils.htmlEscape(
                !isBlank(user.getFullName()) ? user.getFullName().trim() : user.getUsername());
        String safeExpiry = HtmlUtils.htmlEscape(TIME_FORMATTER.format(expiresAt));
        return "<div style=\"font-family:'Segoe UI',Arial,sans-serif;max-width:520px;margin:0 auto;padding:24px;"
                + "background:#ffffff;border:1px solid #e5e7eb;border-radius:12px;color:#111827;\">"
                + "<h2 style=\"margin:0 0 12px;color:#142B4A;font-size:20px;\">Khôi phục mật khẩu UniWork</h2>"
                + "<p style=\"margin:0 0 14px;font-size:14px;line-height:1.6;\">Xin chào <strong>" + safeName
                + "</strong>,</p>"
                + "<p style=\"margin:0 0 18px;font-size:14px;line-height:1.6;\">"
                + "Vui lòng nhập mã xác nhận 6 chữ số dưới đây để hoàn tất đặt lại mật khẩu:</p>"
                + "<div style=\"text-align:center;margin:20px 0;padding:16px;background:#f3f6fb;border-radius:10px;\">"
                + "<span style=\"font-size:32px;font-weight:800;letter-spacing:8px;color:#142B4A;\">"
                + otpCode + "</span></div>"
                + "<p style=\"margin:0 0 10px;font-size:13px;color:#b45309;font-weight:600;\">"
                + "Lưu ý: Mã OTP chỉ có hiệu lực trong " + OTP_EXPIRY_MINUTES + " phút (hết hạn lúc "
                + safeExpiry + ").</p>"
                + "<p style=\"margin:0;font-size:12px;color:#6b7280;\">"
                + "Nếu bạn không thực hiện yêu cầu này, bạn có thể an tâm bỏ qua email này.</p>"
                + "</div>";
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
