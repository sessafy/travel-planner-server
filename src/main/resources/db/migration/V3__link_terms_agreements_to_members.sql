-- 약관 동의 기록 보관 기간이 "탈퇴 후 5년"에서 "탈퇴 후 30일 보관 뒤 파기"로 바뀌었다(AUTH-06, 2026-12-13).
-- 회원 줄도 탈퇴 30일 뒤에 지우므로, 동의 기록을 회원에 외래 키로 묶어서 회원 줄을 지우면 DB가 함께 지우게 한다.
-- V1은 이미 실행된 파일이라 고치지 않고 이 파일로 바꾼다.

ALTER TABLE terms_agreements
    ADD CONSTRAINT fk_terms_agreements_member
        FOREIGN KEY (member_id) REFERENCES members (id) ON DELETE CASCADE;

-- 회원을 지울 때 DB가 그 회원의 동의 기록을 찾는다. 로그인할 때도 회원 번호로 동의 기록을 찾는다.
-- 이 색인이 없으면 매번 표 전체를 훑는다.
CREATE INDEX idx_terms_agreements_member_id ON terms_agreements (member_id);
