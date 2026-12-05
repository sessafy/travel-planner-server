package com.sessafy.travelplanner.reaction.domain;

// 반응 현황(4.1)의 묶음. 반응한 사람만 놓고 센다. (REACT-10~14 제안 기준)
public enum ReactionGroup {
    // 반응한 사람 모두 좋아요
    ALL_LIKE,
    // 좋아요가 절반보다 많음
    MAJORITY_LIKE,
    // 좋아요와 별로가 같음
    SPLIT,
    // 별로가 절반보다 많음
    DISLIKE,
    // 아직 아무도 반응하지 않음. 어느 묶음에도 넣지 않는다
    NONE
}
