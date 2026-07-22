package com.shixun.meetingroom.scheduler;

import com.shixun.meetingroom.service.BookingCompletionService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "app.booking.completion-enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class BookingCompletionScheduler {

    private final BookingCompletionService bookingCompletionService;

    @Scheduled(fixedDelayString = "${app.booking.completion-interval-ms:60000}")
    public void completeExpiredBookings() {
        bookingCompletionService.completeExpiredBookings(100);
    }
}
