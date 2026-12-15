package com.sessafy.travelplanner.member.presentation.dto;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// "12가지 아이콘 이름표 중 하나인가?"를 @Valid 검사에 넣는다.
// 닉네임 모양 검사와 같은 자리에서 걸려서, 틀리면 똑같이 400 BAD_REQUEST가 나간다(API 약속대로).
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ProfileIconValidator.class)
public @interface ValidProfileIcon {

    String message() default "없는 프로필 아이콘입니다";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
