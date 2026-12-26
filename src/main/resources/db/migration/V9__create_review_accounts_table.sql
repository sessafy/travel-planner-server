-- App Store 심사용 계정이 어느 회원인지 기억한다. 항상 한 줄(id = 1)만 있다.
-- 이 파일은 한 번 실행되면 고치지 않는다.

-- 처음에는 비어 있고, 심사용 로그인을 처음 할 때 서버가 회원을 만들어 채운다.
-- 심사자가 탈퇴하면 다음 심사용 로그인 때 새 회원으로 바뀐다.
CREATE TABLE review_accounts (
    id           BIGINT PRIMARY KEY CHECK (id = 1),
    reviewer_id  BIGINT REFERENCES members (id) ON DELETE SET NULL, -- 심사자가 로그인하는 회원
    companion_id BIGINT REFERENCES members (id) ON DELETE SET NULL  -- 예시 여행의 동행자. 아무도 로그인하지 않는다
);

INSERT INTO review_accounts (id) VALUES (1);
