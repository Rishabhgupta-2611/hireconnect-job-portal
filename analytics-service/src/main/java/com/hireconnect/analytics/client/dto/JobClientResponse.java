package com.hireconnect.analytics.client.dto;

import com.hireconnect.analytics.model.JobStatusValue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobClientResponse {

    private Long jobId;
    private String title;
    private String category;
    private UUID postedBy;
    private JobStatusValue status;
    private LocalDateTime postedAt;
    private Long viewCount;
}
