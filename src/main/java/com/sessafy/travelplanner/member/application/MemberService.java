package com.sessafy.travelplanner.member.application;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {

    private final MemberRepository memberRepository;

    public MemberService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    // 출입증(access token)의 회원 번호로 내 정보를 읽는다. 응답 값이 모두 members 표에 있어서 이 표만 읽는다.
    // 회원이 없거나(탈퇴 30일 뒤 지워짐) 탈퇴 상태면 그 출입증은 무효로 본다 → 401 INVALID_TOKEN, 앱은 로그인 화면으로.
    // 출입증은 서명만 확인하므로 탈퇴한 뒤에도 최대 30분은 통과한다. 여기서는 어차피 회원을 읽으니 상태도 함께 본다.
    @Transactional(readOnly = true)
    public MemberInfo getMe(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .filter(found -> !found.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));
        return new MemberInfo(member.getId(), member.getNickname(), member.getProfileIcon());
    }
}
