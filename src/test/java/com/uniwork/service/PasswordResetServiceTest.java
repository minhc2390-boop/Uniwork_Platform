package com.uniwork.service;

import com.uniwork.entity.PasswordResetOtp;
import com.uniwork.entity.Role;
import com.uniwork.entity.User;
import com.uniwork.repository.PasswordResetOtpRepository;
import com.uniwork.repository.UserRepository;
import com.uniwork.service.impl.PasswordResetServiceImpl;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Test cho PasswordResetService (OTP 6 số qua Email & Hết hạn 5 phút)")
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetOtpRepository otpRepository;

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private JavaMailSender mailSender;

    private User activeUser;
    private Instant fixedInstant;
    private Clock fixedClock;
    private PasswordResetServiceImpl passwordResetService;

    @BeforeEach
    void setUp() {
        fixedInstant = Instant.parse("2026-12-05T02:00:00Z");
        fixedClock = Clock.fixed(fixedInstant, ZoneId.of("Asia/Ho_Chi_Minh"));
        passwordResetService = new PasswordResetServiceImpl(
                userRepository, otpRepository, mailSenderProvider, fixedClock);

        activeUser = User.builder()
                .id(10L)
                .username("sv_otp")
                .password("oldpass123")
                .fullName("Nguyễn Văn Test")
                .email("sv_otp@uniwork.edu.vn")
                .role(Role.STUDENT)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Tạo mã OTP đúng 6 chữ số, hạn 5 phút, hủy OTP cũ và gửi email")
    void should_GenerateSixDigitOtpWithFiveMinuteExpiryAndSendEmail() throws Exception {
        PasswordResetOtp staleOtp = PasswordResetOtp.builder()
                .id(1L)
                .user(activeUser)
                .email(activeUser.getEmail())
                .otpCode("111111")
                .createdAt(LocalDateTime.now(fixedClock).minusMinutes(2))
                .expiresAt(LocalDateTime.now(fixedClock).plusMinutes(3))
                .used(false)
                .build();

        when(userRepository.findByEmailIgnoreCase("sv_otp@uniwork.edu.vn")).thenReturn(Optional.of(activeUser));
        when(otpRepository.findByUserAndUsedFalse(activeUser)).thenReturn(List.of(staleOtp));
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        when(otpRepository.save(any(PasswordResetOtp.class))).thenAnswer(inv -> inv.getArgument(0));

        passwordResetService.sendPasswordResetOtp("  SV_OTP@uniwork.edu.vn ");

        assertTrue(staleOtp.getUsed());
        ArgumentCaptor<PasswordResetOtp> otpCaptor = ArgumentCaptor.forClass(PasswordResetOtp.class);
        verify(otpRepository).save(otpCaptor.capture());

        PasswordResetOtp savedOtp = otpCaptor.getValue();
        assertTrue(savedOtp.getOtpCode().matches("^\\d{6}$"), "OTP phải gồm đúng 6 chữ số");
        assertEquals(LocalDateTime.now(fixedClock).plusMinutes(5), savedOtp.getExpiresAt());
        assertFalse(savedOtp.getUsed());

        ArgumentCaptor<MimeMessage> mailCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(1)).send(mailCaptor.capture());
        assertTrue(mailCaptor.getValue().getSubject().contains(savedOtp.getOtpCode()));
    }

    @Test
    @DisplayName("Từ chối gửi OTP khi SMTP chưa cấu hình username/password")
    void should_FailSendOtp_When_SmtpCredentialsMissing() {
        JavaMailSenderImpl unconfiguredSender = new JavaMailSenderImpl();
        unconfiguredSender.setHost("smtp.gmail.com");
        Properties props = new Properties();
        props.setProperty("mail.smtp.auth", "true");
        unconfiguredSender.setJavaMailProperties(props);

        when(userRepository.findByEmailIgnoreCase("sv_otp@uniwork.edu.vn")).thenReturn(Optional.of(activeUser));
        when(otpRepository.findByUserAndUsedFalse(activeUser)).thenReturn(List.of());
        when(mailSenderProvider.getIfAvailable()).thenReturn(unconfiguredSender);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> passwordResetService.sendPasswordResetOtp("sv_otp@uniwork.edu.vn"));
        assertTrue(ex.getMessage().contains("chưa cấu hình"));
    }

    @Test
    @DisplayName("Từ chối gửi OTP khi tài khoản bị tạm khóa hoặc email không tồn tại")
    void should_FailSendOtp_When_UserMissingOrLocked() {
        when(userRepository.findByEmailIgnoreCase("none@uniwork.edu.vn")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.sendPasswordResetOtp("none@uniwork.edu.vn"));

        activeUser.setActive(false);
        when(userRepository.findByEmailIgnoreCase("sv_otp@uniwork.edu.vn")).thenReturn(Optional.of(activeUser));
        IllegalArgumentException lockedEx = assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.sendPasswordResetOtp("sv_otp@uniwork.edu.vn"));
        assertTrue(lockedEx.getMessage().contains("tạm khóa"));
    }

    @Test
    @DisplayName("Xác thực thành công khi mã OTP đúng và còn trong hạn 5 phút")
    void should_ResetPassword_When_OtpMatchesBeforeFiveMinutes() {
        LocalDateTime created = LocalDateTime.now(fixedClock);
        Clock withinWindowClock = Clock.fixed(fixedInstant.plusSeconds(299), ZoneId.of("Asia/Ho_Chi_Minh"));
        PasswordResetServiceImpl verifyService = new PasswordResetServiceImpl(
                userRepository, otpRepository, mailSenderProvider, withinWindowClock);

        PasswordResetOtp activeOtp = PasswordResetOtp.builder()
                .id(5L)
                .user(activeUser)
                .email(activeUser.getEmail())
                .otpCode("048291")
                .createdAt(created)
                .expiresAt(created.plusMinutes(5))
                .used(false)
                .attempts(0)
                .build();

        when(userRepository.findByEmailIgnoreCase("sv_otp@uniwork.edu.vn")).thenReturn(Optional.of(activeUser));
        when(otpRepository.findTopByUserAndUsedFalseOrderByCreatedAtDesc(activeUser)).thenReturn(Optional.of(activeOtp));

        assertEquals(1L, verifyService.getRemainingOtpSeconds("sv_otp@uniwork.edu.vn"));

        verifyService.verifyOtpAndResetPassword("sv_otp@uniwork.edu.vn", "048291", "newpass2026");

        assertTrue(activeOtp.getUsed());
        assertEquals("newpass2026", activeUser.getPassword());
        verify(userRepository, times(1)).save(activeUser);
    }

    @Test
    @DisplayName("Từ chối đặt lại mật khẩu và đánh dấu hết hạn khi mã OTP quá 5 phút")
    void should_RejectAndMarkUsed_When_OtpExpiredAfterFiveMinutes() {
        LocalDateTime created = LocalDateTime.now(fixedClock);
        Clock expiredClock = Clock.fixed(fixedInstant.plusSeconds(301), ZoneId.of("Asia/Ho_Chi_Minh"));
        PasswordResetServiceImpl expiredService = new PasswordResetServiceImpl(
                userRepository, otpRepository, mailSenderProvider, expiredClock);

        PasswordResetOtp expiredOtp = PasswordResetOtp.builder()
                .id(6L)
                .user(activeUser)
                .email(activeUser.getEmail())
                .otpCode("654321")
                .createdAt(created)
                .expiresAt(created.plusMinutes(5))
                .used(false)
                .attempts(0)
                .build();

        when(userRepository.findByEmailIgnoreCase("sv_otp@uniwork.edu.vn")).thenReturn(Optional.of(activeUser));
        when(otpRepository.findTopByUserAndUsedFalseOrderByCreatedAtDesc(activeUser)).thenReturn(Optional.of(expiredOtp));

        assertEquals(0L, expiredService.getRemainingOtpSeconds("sv_otp@uniwork.edu.vn"));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> expiredService.verifyOtpAndResetPassword("sv_otp@uniwork.edu.vn", "654321", "newpass2026"));

        assertTrue(ex.getMessage().contains("hết hạn"));
        assertTrue(expiredOtp.getUsed());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Giới hạn tối đa 5 lần nhập sai OTP trước khi vô hiệu hóa mã")
    void should_LockOtpAfterMaxWrongAttempts() {
        LocalDateTime created = LocalDateTime.now(fixedClock);
        PasswordResetOtp activeOtp = PasswordResetOtp.builder()
                .id(7L)
                .user(activeUser)
                .email(activeUser.getEmail())
                .otpCode("999000")
                .createdAt(created)
                .expiresAt(created.plusMinutes(5))
                .used(false)
                .attempts(4)
                .build();

        when(userRepository.findByEmailIgnoreCase("sv_otp@uniwork.edu.vn")).thenReturn(Optional.of(activeUser));
        when(otpRepository.findTopByUserAndUsedFalseOrderByCreatedAtDesc(activeUser)).thenReturn(Optional.of(activeOtp));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> passwordResetService.verifyOtpAndResetPassword("sv_otp@uniwork.edu.vn", "123456", "newpass2026"));

        assertTrue(ex.getMessage().contains("quá 5 lần"));
        assertEquals(5, activeOtp.getAttempts());
        assertTrue(activeOtp.getUsed());
        verify(userRepository, never()).save(any());
    }
}
