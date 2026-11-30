package com.uniwork.service.impl;

import com.uniwork.entity.JobCategory;
import com.uniwork.exception.ResourceNotFoundException;
import com.uniwork.repository.JobCategoryRepository;
import com.uniwork.repository.JobPostingRepository;
import com.uniwork.service.JobCategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class JobCategoryServiceImpl implements JobCategoryService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "code", "name", "active");

    private final JobCategoryRepository jobCategoryRepository;
    private final JobPostingRepository jobPostingRepository;

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = "activeJobCategories")
    public List<JobCategory> getAllActiveCategories() {
        return jobCategoryRepository.findByActiveTrue();
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobCategory> getAllCategories() {
        return jobCategoryRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobCategory> getCategoriesPage(int page, int size, String sortField, String sortDir) {
        String safeField = (sortField != null && ALLOWED_SORT_FIELDS.contains(sortField)) ? sortField : "id";
        Sort.Direction direction = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(size, 1);

        Sort sort = Sort.by(direction, safeField);
        Pageable pageable = PageRequest.of(safePage, safeSize, sort);
        Page<JobCategory> result = jobCategoryRepository.findAll(pageable);

        if (result.getTotalPages() > 0 && safePage >= result.getTotalPages()) {
            result = jobCategoryRepository.findAll(PageRequest.of(result.getTotalPages() - 1, safeSize, sort));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public JobCategory getCategoryById(Long id) {
        return jobCategoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy danh mục ngành nghề: " + id));
    }

    @Override
    @CacheEvict(value = "activeJobCategories", allEntries = true)
    public JobCategory saveCategory(JobCategory category) {
        return jobCategoryRepository.save(category);
    }

    @Override
    @CacheEvict(value = "activeJobCategories", allEntries = true)
    public JobCategory createCategory(JobCategory category) {
        normalizeAndValidate(category, null);
        category.setId(null);
        if (category.getActive() == null) {
            category.setActive(Boolean.TRUE);
        }
        return jobCategoryRepository.save(category);
    }

    @Override
    @CacheEvict(value = "activeJobCategories", allEntries = true)
    public JobCategory updateCategory(JobCategory category) {
        if (category.getId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn danh mục từ bảng trước khi cập nhật!");
        }
        JobCategory existing = getCategoryById(category.getId());
        normalizeAndValidate(category, existing.getId());
        existing.setName(category.getName());
        existing.setCode(category.getCode());
        existing.setIcon(category.getIcon());
        existing.setDescription(category.getDescription());
        existing.setActive(category.getActive() != null ? category.getActive() : Boolean.FALSE);
        return jobCategoryRepository.save(existing);
    }

    @Override
    @CacheEvict(value = "activeJobCategories", allEntries = true)
    public void deleteCategoryById(Long id) {
        if (!jobCategoryRepository.existsById(id)) {
            throw new ResourceNotFoundException("Không tìm thấy danh mục ngành nghề: " + id);
        }
        if (jobPostingRepository.existsByCategoryId(id)) {
            throw new IllegalStateException(
                    "Không thể xóa danh mục ID " + id + " vì đang có tin tuyển dụng liên kết (ràng buộc khóa ngoại)."
            );
        }
        jobCategoryRepository.deleteById(id);
    }

    private void normalizeAndValidate(JobCategory category, Long excludeId) {
        String name = category.getName() != null ? category.getName().trim() : "";
        String code = category.getCode() != null ? category.getCode().trim().toUpperCase() : "";
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Tên danh mục ngành nghề không được để trống!");
        }
        if (code.isEmpty()) {
            throw new IllegalArgumentException("Mã danh mục (Code) không được để trống!");
        }
        boolean duplicateCode = excludeId == null
                ? jobCategoryRepository.existsByCodeIgnoreCase(code)
                : jobCategoryRepository.existsByCodeIgnoreCaseAndIdNot(code, excludeId);
        if (duplicateCode) {
            throw new IllegalArgumentException("Mã danh mục '" + code + "' đã tồn tại!");
        }
        boolean duplicateName = excludeId == null
                ? jobCategoryRepository.existsByNameIgnoreCase(name)
                : jobCategoryRepository.existsByNameIgnoreCaseAndIdNot(name, excludeId);
        if (duplicateName) {
            throw new IllegalArgumentException("Tên danh mục '" + name + "' đã tồn tại!");
        }
        category.setName(name);
        category.setCode(code);
        category.setIcon(category.getIcon() != null ? category.getIcon().trim() : null);
        category.setDescription(category.getDescription() != null ? category.getDescription().trim() : null);
    }
}
