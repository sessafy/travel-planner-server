#!/usr/bin/env bash
# DB 전체를 파일 하나로 떠서 S3에 올린다. 서버의 cron이 매일 한 번 실행한다.
#
# 실행: BACKUP_BUCKET=버킷이름 ./backup-db.sh
# - S3 비밀 키를 서버에 저장하지 않는다. 서버에 붙인 IAM 역할의 임시 열쇠를 실행할 때마다 받는다.
#   그 역할은 backups/ 에 올리기만 할 수 있다(읽기·삭제 불가).
# - 오래된 백업은 이 스크립트가 아니라 S3 수명 주기 규칙이 14일 뒤에 지운다.
# - 중간에 하나라도 실패하면 바로 멈추고 0이 아닌 값으로 끝난다.
#
# 되돌리기: 백업 파일을 S3에서 받아 "빈 DB"에 넣는다.
#   docker exec -i <빈 DB 컨테이너> pg_restore -U <사용자> -d <DB> --no-owner --exit-on-error < 받은파일.dump
set -euo pipefail
umask 077 # 임시 파일은 만든 사람만 읽을 수 있게 한다(회원 정보가 들어 있다)

BUCKET="${BACKUP_BUCKET:?BACKUP_BUCKET에 버킷 이름을 넣어 주세요}"
REGION="${BACKUP_REGION:-ap-southeast-2}"
CONTAINER="${BACKUP_DB_CONTAINER:-travel-planner-db}"
METADATA="http://169.254.169.254/latest"

log() { echo "$(date -u +%Y-%m-%dT%H:%M:%SZ) $*"; }
trap 'log "백업 실패 (${LINENO}번째 줄)" >&2' ERR

work_dir="$(mktemp -d)"
trap 'rm -rf "$work_dir"' EXIT
dump="$work_dir/db.dump"

# 1. DB를 뜬다. 뜨는 동안에도 앱은 계속 읽고 쓸 수 있다.
docker exec "$CONTAINER" sh -c 'pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB"' > "$dump"
# 파일이 중간에 잘리지 않았는지, 목차를 읽어서 확인한다.
docker exec -i "$CONTAINER" pg_restore --list < "$dump" > /dev/null

# 2. 이 서버에 붙은 IAM 역할의 임시 열쇠를 받는다.
imds_token="$(curl -fsS -m 5 -X PUT "$METADATA/api/token" -H 'X-aws-ec2-metadata-token-ttl-seconds: 60')"
imds() { curl -fsS -m 5 -H "X-aws-ec2-metadata-token: $imds_token" "$METADATA/meta-data/iam/security-credentials/$1"; }
credentials="$(imds "$(imds '')")"
field() { python3 -c 'import json,sys; print(json.load(sys.stdin)[sys.argv[1]])' "$1" <<< "$credentials"; }

# 3. S3에 올린다. 열쇠는 명령줄에 쓰면 다른 프로그램이 볼 수 있어서 표준 입력(-K -)으로 넘긴다.
key="backups/travel-planner-$(date -u +%Y%m%dT%H%M%SZ).dump"
curl -fsS -m 300 --retry 3 -K - \
    --aws-sigv4 "aws:amz:$REGION:s3" \
    -H "x-amz-content-sha256: $(sha256sum "$dump" | cut -d' ' -f1)" \
    -T "$dump" -D "$work_dir/headers" -o /dev/null \
    "https://$BUCKET.s3.$REGION.amazonaws.com/$key" <<EOF
user = "$(field AccessKeyId):$(field SecretAccessKey)"
header = "x-amz-security-token: $(field Token)"
EOF

# 4. S3가 받은 파일의 지문(ETag = MD5)이 우리 파일과 같은지 확인한다.
expected="$(md5sum "$dump" | cut -d' ' -f1)"
actual="$(tr -d '\r"' < "$work_dir/headers" | awk 'tolower($1) == "etag:" { value = $2 } END { print value }')"
if [[ "$expected" != "$actual" ]]; then
    log "백업 실패: S3에 올라간 파일이 원본과 다르다" >&2
    exit 1
fi

# 시험할 때만: 올린 것과 같은 파일을 이 경로에도 남긴다.
if [[ -n "${BACKUP_KEEP_COPY:-}" ]]; then cp "$dump" "$BACKUP_KEEP_COPY"; fi

log "백업 성공: $key ($(stat -c %s "$dump") bytes)"
