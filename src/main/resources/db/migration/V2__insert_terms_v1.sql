-- 1차 약관 3개, 모두 필수, 버전 1. 내용은 노션 공개 페이지(notion.site)로 연결한다.
-- 약관이 바뀌면 이 줄을 고치지 않고, version을 올린 새 줄을 넣는 V 파일을 새로 만든다.
-- 노션 페이지도 버전마다 새로 만들고 옛 페이지는 지우지 않는다(04 F26, PM 전달 2026-12-13).

INSERT INTO terms (type, version, title, required, content_url, created_at) VALUES
    ('SERVICE', 1, '서비스 이용약관', TRUE,
     'https://legendary-skirt-2cd.notion.site/434c817b5c4181a1954adc85e2336b00', CURRENT_TIMESTAMP),
    ('PRIVACY', 1, '개인정보 수집·이용 동의', TRUE,
     'https://legendary-skirt-2cd.notion.site/434c817b5c41814eafdaf5ad17299db7', CURRENT_TIMESTAMP),
    ('AGE_14', 1, '만 14세 이상입니다', TRUE, NULL, CURRENT_TIMESTAMP);
