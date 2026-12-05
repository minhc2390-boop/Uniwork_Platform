package com.uniwork.service;

import com.uniwork.entity.Employer;
import com.uniwork.entity.User;
import com.uniwork.dto.EmployerRegisterDTO;

import java.util.List;
import java.util.Optional;

/**
 * Service quản lý thông tin Nhà Tuyển Dụng / Doanh nghiệp
 * 
 * @author Hùng Anh - Company Admin Portal (Phần Tin Tuyển Dụng)
 */
public interface EmployerService {
    Employer registerEmployerAccount(EmployerRegisterDTO dto);

    Optional<Employer> findByUserId(Long userId);

    Employer getOrCreateEmployerForUser(User user);

    Employer getEmployerById(Long id);

    Employer saveEmployer(Employer employer);

    List<Employer> getAllEmployers();

    List<Employer> getPublicApprovedEmployers();

    boolean isPublicApprovedEmployer(Long id);

    List<Employer> getEmployersByStatus(String status);

    Employer approveEmployer(Long id);

    Employer lockEmployer(Long id);

    Employer unlockEmployer(Long id);

    long countEmployersByStatus(String status);

    long countTotalEmployers();
}
