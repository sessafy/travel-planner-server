package com.sessafy.travelplanner.member.presentation.dto;

import com.sessafy.travelplanner.member.domain.ProfileIcons;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

// 이름표 목록은 ProfileIcons 한 곳에만 둔다. 여기서는 그 목록에 있는지만 본다.
public class ProfileIconValidator implements ConstraintValidator<ValidProfileIcon, String> {

    @Override
    public boolean isValid(String icon, ConstraintValidatorContext context) {
        // null은 같은 칸의 @NotBlank가 따로 막는다. 여기서는 목록 확인만 한다.
        return icon == null || ProfileIcons.isValid(icon);
    }
}
