package com.sessafy.travelplanner.candidate.application;

import java.util.List;

public record CandidateList(List<CandidateView> candidates, int hiddenCandidateCount) {
}
