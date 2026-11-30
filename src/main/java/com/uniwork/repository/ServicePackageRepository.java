package com.uniwork.repository;

import com.uniwork.entity.ServicePackage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/** Repository quản lý gói dịch vụ tuyển dụng. */
@Repository
public interface ServicePackageRepository extends JpaRepository<ServicePackage, Long> {
    List<ServicePackage> findByActiveTrueOrderByPriceAsc();
    List<ServicePackage> findAllByOrderByCreatedAtDesc();
}
