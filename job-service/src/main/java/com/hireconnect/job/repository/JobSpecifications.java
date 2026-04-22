package com.hireconnect.job.repository;

import com.hireconnect.job.dto.JobSearchRequest;
import com.hireconnect.job.entity.Job;
import com.hireconnect.job.enums.JobStatus;
import org.springframework.data.jpa.domain.Specification;

public final class JobSpecifications {

    private JobSpecifications() {
    }

    public static Specification<Job> withFilters(JobSearchRequest request) {
        return Specification.where(statusFilter(request.getStatus()))
                .and(titleContains(request.getTitle()))
                .and(categoryEquals(request.getCategory()))
                .and(locationContains(request.getLocation()))
                .and(salaryOverlap(request.getSalaryMin(), request.getSalaryMax()))
                .and(experienceAtMost(request.getExperienceRequired()))
                .and(postedByEquals(request.getPostedBy()));
    }

    private static Specification<Job> statusFilter(JobStatus status) {
        return (root, query, criteriaBuilder) -> status == null
                ? criteriaBuilder.notEqual(root.get("status"), JobStatus.DELETED)
                : criteriaBuilder.equal(root.get("status"), status);
    }

    private static Specification<Job> titleContains(String title) {
        return (root, query, criteriaBuilder) ->
                title == null || title.isBlank()
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("title")),
                        "%" + title.trim().toLowerCase() + "%");
    }

    private static Specification<Job> categoryEquals(String category) {
        return (root, query, criteriaBuilder) ->
                category == null || category.isBlank()
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.equal(
                        criteriaBuilder.lower(root.get("category")),
                        category.trim().toLowerCase());
    }

    private static Specification<Job> locationContains(String location) {
        return (root, query, criteriaBuilder) ->
                location == null || location.isBlank()
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("location")),
                        "%" + location.trim().toLowerCase() + "%");
    }

    private static Specification<Job> salaryOverlap(Double salaryMin, Double salaryMax) {
        return (root, query, criteriaBuilder) -> {
            if (salaryMin == null && salaryMax == null) {
                return criteriaBuilder.conjunction();
            }
            if (salaryMin != null && salaryMax != null) {
                return criteriaBuilder.and(
                        criteriaBuilder.greaterThanOrEqualTo(root.get("maxSalary"), salaryMin),
                        criteriaBuilder.lessThanOrEqualTo(root.get("minSalary"), salaryMax)
                );
            }
            if (salaryMin != null) {
                return criteriaBuilder.greaterThanOrEqualTo(root.get("maxSalary"), salaryMin);
            }
            return criteriaBuilder.lessThanOrEqualTo(root.get("minSalary"), salaryMax);
        };
    }

    private static Specification<Job> experienceAtMost(Integer experienceRequired) {
        return (root, query, criteriaBuilder) ->
                experienceRequired == null
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.lessThanOrEqualTo(root.get("experienceRequired"), experienceRequired);
    }

    private static Specification<Job> postedByEquals(java.util.UUID postedBy) {
        return (root, query, criteriaBuilder) ->
                postedBy == null
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.equal(root.get("postedBy"), postedBy);
    }
}
