package com.sessafy.travelplanner.auth.infrastructure.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class AppleTokenCipherTest {

    private static final String APPLE_REFRESH_TOKEN = "r0123456789abcdef0123456789abcdef.0.abcd.test-only";

    private static AppleTokenCipher cipherWith(String rawKey) {
        String key = Base64.getEncoder().encodeToString(rawKey.getBytes());
        return new AppleTokenCipher(new AppleProperties("com.kyh.travelplanner", null, null, null, null, key));
    }

    private final AppleTokenCipher cipher = cipherWith("test-only-encryption-key-32byte!");

    @Test
    void 잠근_값을_같은_열쇠로_열면_원래_값이_나온다() {
        String stored = cipher.encrypt(APPLE_REFRESH_TOKEN);

        assertThat(stored).doesNotContain("r0123456789");
        assertThat(cipher.decrypt(stored)).isEqualTo(APPLE_REFRESH_TOKEN);
    }

    @Test
    void 같은_값을_두_번_잠가도_결과가_다르다() {
        // 잠글 때마다 무작위 iv를 새로 뽑아서, DB만 보고는 같은 토큰인지 알 수 없다.
        assertThat(cipher.encrypt(APPLE_REFRESH_TOKEN)).isNotEqualTo(cipher.encrypt(APPLE_REFRESH_TOKEN));
    }

    @Test
    void 다른_열쇠로는_열_수_없다() {
        String stored = cipher.encrypt(APPLE_REFRESH_TOKEN);
        AppleTokenCipher otherCipher = cipherWith("another-test-key-32-bytes-long!!");

        assertThatThrownBy(() -> otherCipher.decrypt(stored)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void DB의_암호문을_한_글자라도_바꾸면_열_때_알아챈다() {
        byte[] bytes = Base64.getDecoder().decode(cipher.encrypt(APPLE_REFRESH_TOKEN));
        bytes[bytes.length - 1] ^= 1;
        String tampered = Base64.getEncoder().encodeToString(bytes);

        assertThatThrownBy(() -> cipher.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 열쇠가_32바이트가_아니면_서버가_켜지지_않는다() {
        assertThatThrownBy(() -> cipherWith("too-short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32바이트");
    }
}
