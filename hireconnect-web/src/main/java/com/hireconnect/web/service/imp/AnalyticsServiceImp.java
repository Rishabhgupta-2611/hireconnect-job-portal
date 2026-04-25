package com.hireconnect.web.service.imp;

import com.hireconnect.web.client.AnalyticsClient;
import com.hireconnect.web.dto.AnalyticsDto;
import com.hireconnect.web.exception.ServiceUnavailableException;
import com.hireconnect.web.service.AnalyticsService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AnalyticsServiceImp implements AnalyticsService {

    private final AnalyticsClient analyticsClient;

    @Override
    public AnalyticsDto getCurrentRecruiterAnalytics() {
        try {
            return analyticsClient.getRecruiterSummary();
        } catch (FeignException.NotFound ex) {
            return AnalyticsDto.builder().build();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load recruiter analytics.");
        }
    }

    @Override
    public AnalyticsDto getPlatformAnalytics() {
        try {
            return analyticsClient.getPlatformSummary();
        } catch (FeignException.NotFound ex) {
            return AnalyticsDto.builder().build();
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Unable to load platform analytics.");
        }
    }
}
