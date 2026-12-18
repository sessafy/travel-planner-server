package com.sessafy.travelplanner.trip.application;

import com.sessafy.travelplanner.trip.domain.TripRole;

public record TripMemberInfo(Long memberId, String nickname, String profileIcon, TripRole role) {
}
