package com.sessafy.travelplanner.reaction.presentation.dto;

import com.sessafy.travelplanner.reaction.domain.ReactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ReactionRequest(
        @Schema(description = "LIKE: 좋아요, DISLIKE: 별로", example = "LIKE")
        @NotNull
        ReactionType type
) {
}
