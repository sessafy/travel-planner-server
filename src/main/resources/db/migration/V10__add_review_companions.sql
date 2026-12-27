-- 심사용 예시 여행을 풍성하게 보여 주려고 동행자를 1명에서 3명으로 늘린다.
-- 이 파일은 한 번 실행되면 고치지 않는다.

ALTER TABLE review_accounts ADD COLUMN second_companion_id BIGINT REFERENCES members (id) ON DELETE SET NULL;
ALTER TABLE review_accounts ADD COLUMN third_companion_id  BIGINT REFERENCES members (id) ON DELETE SET NULL;
