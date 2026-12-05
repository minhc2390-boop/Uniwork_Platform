package com.uniwork.repository;

import com.uniwork.entity.PasswordResetOtp;
import com.uniwork.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, Long> {

    Optional<PasswordResetOtp> findTopByUserAndUsedFalseOrderByCreatedAtDesc(User user);

    List<PasswordResetOtp> findByUserAndUsedFalse(User user);
}
