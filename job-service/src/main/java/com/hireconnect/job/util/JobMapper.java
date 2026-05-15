package com.hireconnect.job.util;

import com.hireconnect.job.dto.JobRequest;
import com.hireconnect.job.dto.JobResponse;
import com.hireconnect.job.entity.Job;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class JobMapper {

    public Job toEntity(JobRequest request, UUID recruiterId) {
        return Job.builder()
                .title(request.getTitle().trim())
                .category(request.getCategory().trim())
                .type(request.getType())
                .location(request.getLocation().trim())
                .minSalary(request.getSalaryMin())
                .maxSalary(request.getSalaryMax())
                .description(request.getDescription().trim())
                .skills(normalizeSkills(request.getSkills()))
                .experienceRequired(request.getExperienceRequired())
                .postedBy(recruiterId)
                .company(normalizeCompany(request.getCompany()))
                .build();
    }

    public void updateEntity(Job job, JobRequest request) {
        job.setTitle(request.getTitle().trim());
        job.setCategory(request.getCategory().trim());
        job.setType(request.getType());
        job.setLocation(request.getLocation().trim());
        job.setMinSalary(request.getSalaryMin());
        job.setMaxSalary(request.getSalaryMax());
        job.setDescription(request.getDescription().trim());
        job.setSkills(normalizeSkills(request.getSkills()));
        job.setExperienceRequired(request.getExperienceRequired());
        job.setCompany(normalizeCompany(request.getCompany()));
    }

    public JobResponse toResponse(Job job) {
        return JobResponse.builder()
                .jobId(job.getJobId())
                .title(job.getTitle())
                .category(job.getCategory())
                .type(job.getType())
                .location(job.getLocation())
                .minSalary(job.getMinSalary())
                .maxSalary(job.getMaxSalary())
                .description(job.getDescription())
                .skills(job.getSkills())
                .experienceRequired(job.getExperienceRequired())
                .postedBy(job.getPostedBy())
                .status(job.getStatus())
                .postedAt(job.getPostedAt())
                .company(job.getCompany())
                .viewCount(job.getViewCount())
                .build();
    }

    private List<String> normalizeSkills(List<String> skills) {
        return skills.stream()
                .map(String::trim)
                .filter(skill -> !skill.isEmpty())
                .distinct()
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    private String normalizeCompany(String company) {
        return company == null || company.isBlank() ? null : company.trim();
    }
}
