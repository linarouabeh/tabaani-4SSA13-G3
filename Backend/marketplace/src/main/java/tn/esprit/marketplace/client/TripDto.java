package tn.esprit.marketplace.client;

import java.time.LocalDate;
import java.util.List;

public record TripDto(Long id, String title, LocalDate startDate, LocalDate endDate,
                      Long placeId, String status, List<Long> participantIds) {}
