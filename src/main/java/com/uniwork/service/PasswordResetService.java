package com.uniwork.service;

public interface PasswordResetService {

    int OTP_LENGTH = 6;
    int OTP_EXPIRY_MINUTES = 5;
    int MAX_OTP_ATTEMPTS = 5;

    /**
     * Tạo mã OTP 6 chữ số có hiệu lực trong 5 phút và gửi tới email người dùng đã đăng ký.
     */
    void sendPasswordResetOtp(String email);

    /**
     * Xác thực mã OTP 6 chữ số chưa hết hạn và đặt lại mật khẩu mới cho tài khoản.
     */
    void verifyOtpAndResetPassword(String email, String otpCode, String newPassword);

    /**
     * Số giây còn lại trước khi mã OTP gần nhất hết hạn (0 nếu không có hoặc đã hết hạn).
     */
    long getRemainingOtpSeconds(String email);
}
