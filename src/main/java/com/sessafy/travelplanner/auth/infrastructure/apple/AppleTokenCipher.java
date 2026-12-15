package com.sessafy.travelplanner.auth.infrastructure.apple;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

// Apple refresh token을 DB에 넣기 전에 잠그고(encrypt), 탈퇴 때 꺼내서 연다(decrypt).
//
// 해시가 아니라 암호화인 이유: 우리 refresh token은 앱이 원래 값을 들고 와서 비교만 하면 되지만,
// Apple 토큰은 탈퇴 때 서버가 원래 값을 Apple에 보내야 한다. 그래서 되돌릴 수 있어야 한다.
//
// 방식: AES-256-GCM. Java에 들어 있는 표준 방식이다. GCM은 누가 DB의 암호문을 몰래 바꾸면 열 때 알아챈다.
// 열쇠는 DB가 아니라 .env에 있다. DB만 털려서는 열 수 없다.
//
// 저장 모양: Base64( iv 12바이트 + 암호문 + 확인 꼬리표 16바이트 )
// iv는 잠글 때마다 새로 뽑는 무작위 값이다. 같은 토큰을 두 번 잠가도 결과가 달라서 같은 값인지 알 수 없다.
//
// 동시성: Cipher 객체는 여러 스레드가 같이 쓰면 안전하지 않다. 그래서 부를 때마다 새로 만든다.
//         열쇠(SecretKey)와 SecureRandom은 같이 써도 안전하다.
@Component
public class AppleTokenCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public AppleTokenCipher(AppleProperties properties) {
        if (properties.tokenEncryptionKey() == null || properties.tokenEncryptionKey().isBlank()) {
            throw new IllegalStateException("APPLE_TOKEN_ENCRYPTION_KEY가 비어 있습니다");
        }
        byte[] keyBytes = Base64.getDecoder().decode(properties.tokenEncryptionKey());
        // 열쇠 길이가 틀리면 서버가 켜지지 않게 한다. 잘못된 열쇠로 잠근 토큰이 쌓이는 것보다 낫다.
        if (keyBytes.length != KEY_BYTES) {
            throw new IllegalStateException("APPLE_TOKEN_ENCRYPTION_KEY는 32바이트여야 합니다. 예: openssl rand -base64 32");
        }
        this.key = new SecretKeySpec(keyBytes, "AES");
    }

    public String encrypt(String plainText) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(IV_BYTES + encrypted.length).put(iv).put(encrypted).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Apple 토큰을 잠그지 못했습니다", e);
        }
    }

    // 열쇠가 다르거나 암호문이 바뀌었으면 GCM 확인에 실패해서 예외가 난다.
    public String decrypt(String stored) {
        byte[] bytes = Base64.getDecoder().decode(stored);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES));
            byte[] plain = cipher.doFinal(bytes, IV_BYTES, bytes.length - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Apple 토큰을 열지 못했습니다. 열쇠가 바뀌었거나 값이 망가졌습니다", e);
        }
    }
}
