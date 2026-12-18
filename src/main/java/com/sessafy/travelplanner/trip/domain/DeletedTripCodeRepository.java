package com.sessafy.travelplanner.trip.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DeletedTripCodeRepository extends JpaRepository<DeletedTripCode, String> {
}
