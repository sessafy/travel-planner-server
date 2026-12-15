package com.sessafy.travelplanner.member.application;

import com.sessafy.travelplanner.common.exception.BusinessException;
import com.sessafy.travelplanner.common.exception.ErrorCode;
import com.sessafy.travelplanner.member.domain.Member;
import com.sessafy.travelplanner.member.domain.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {

    // members.nickname의 UNIQUE. V1 파일에서 이름을 따로 주지 않아 PostgreSQL이 붙인 기본 이름이다.
    static final String NICKNAME_UNIQUE = "members_nickname_key";

    private final MemberRepository memberRepository;
    private final Clock clock;

    public MemberService(MemberRepository memberRepository, Clock clock) {
        this.memberRepository = memberRepository;
        this.clock = clock;
    }

    // 출입증(access token)의 회원 번호로 내 정보를 읽는다. 응답 값이 모두 members 표에 있어서 이 표만 읽는다.
    @Transactional(readOnly = true)
    public MemberInfo getMe(Long memberId) {
        return toInfo(findActiveMember(memberId));
    }

    // 닉네임과 아이콘을 한 번에 바꾼다. 모양 검사(2~13자, 한글·영문·숫자, 12가지 아이콘)는 요청을 받을 때(@Valid) 끝났다.
    // 앱은 바꾸지 않은 값도 지금 값 그대로 보낸다. 그래서 중복 검사는 "다른 회원이 쓰나?"만 본다.
    // 내 닉네임 그대로면 검사하지 않는다(검사하면 자기 닉네임에 409가 나서 아이콘만 바꾸는 것도 못 한다).
    @Transactional
    public MemberInfo updateProfile(Long memberId, String nickname, String profileIcon) {
        Member member = findActiveMember(memberId);
        boolean nicknameChanged = !member.getNickname().equals(nickname);
        if (nicknameChanged && memberRepository.existsByNickname(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }
        member.changeProfile(nickname, profileIcon, LocalDateTime.now(clock));
        flushNicknameChange();
        return toInfo(member);
    }

    // 회원이 없거나(탈퇴 30일 뒤 지워짐) 탈퇴 상태면 그 출입증은 무효로 본다 → 401 INVALID_TOKEN, 앱은 로그인 화면으로.
    // 출입증은 서명만 확인하므로 탈퇴한 뒤에도 최대 30분은 통과한다. 어차피 회원을 읽으니 상태도 함께 본다.
    private Member findActiveMember(Long memberId) {
        return memberRepository.findById(memberId)
                .filter(found -> !found.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_TOKEN));
    }

    // 두 사람이 같은 닉네임으로 동시에 바꾸면 위 검사는 둘 다 통과할 수 있다.
    // 그때는 DB의 UNIQUE가 늦은 쪽을 거절한다. 지금 DB에 보내서(flush) 그 거절을 여기서 받아 409로 바꾼다.
    // flush하지 않으면 거절이 메서드가 끝난 뒤(커밋할 때) 나서 500이 된다.
    private void flushNicknameChange() {
        try {
            memberRepository.flush();
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException cause
                    && NICKNAME_UNIQUE.equals(cause.getConstraintName())) {
                throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
            }
            throw e;
        }
    }

    private MemberInfo toInfo(Member member) {
        return new MemberInfo(member.getId(), member.getNickname(), member.getProfileIcon());
    }
}
