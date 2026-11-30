package com.uniwork.service;

import com.uniwork.entity.JobCategory;
import org.springframework.data.domain.Page;

import java.util.List;

public interface JobCategoryService {
    List<JobCategory> getAllActiveCategories();
    List<JobCategory> getAllCategories();
    Page<JobCategory> getCategoriesPage(int page, int size, String sortField, String sortDir);
    JobCategory getCategoryById(Long id);
    JobCategory saveCategory(JobCategory category);
    JobCategory createCategory(JobCategory category);
    JobCategory updateCategory(JobCategory category);
    void deleteCategoryById(Long id);
}
