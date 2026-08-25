package com.servicecloud.common.util;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES 加解密, 用于开放平台 AppSecret 落库加密
 * <p>
 * 说明: IV 随机生成并拼接在密文头部, 避免相同明文产生相同密文;
 * 密钥由配置口令经 SHA-256 派生为 128bit
 */
public final class AesUtils {

    private static final String ALG = "AES/CBC/PKCS5Padding";
    private static final int IV_LEN = 16;

    private AesUtils() {
    }

    private static SecretKeySpec keyOf(String password) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] keyBytes = new byte[16];
        System.arraycopy(sha.digest(password.getBytes(StandardCharsets.UTF_8)), 0, keyBytes, 0, 16);
        return new SecretKeySpec(keyBytes, "AES");
    }

    public static String encrypt(String plain, String password) {
        try {
            byte[] iv = new byte[IV_LEN];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance(ALG);
            cipher.init(Cipher.ENCRYPT_MODE, keyOf(password), new IvParameterSpec(iv));
            byte[] body = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[IV_LEN + body.length];
            System.arraycopy(iv, 0, out, 0, IV_LEN);
            System.arraycopy(body, 0, out, IV_LEN, body.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("aes encrypt failed", e);
        }
    }

    public static String decrypt(String cipherText, String password) {
        try {
            byte[] raw = Base64.getDecoder().decode(cipherText);
            Cipher cipher = Cipher.getInstance(ALG);
            cipher.init(Cipher.DECRYPT_MODE, keyOf(password),
                    new IvParameterSpec(raw, 0, IV_LEN));
            return new String(cipher.doFinal(raw, IV_LEN, raw.length - IV_LEN), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("aes decrypt failed", e);
        }
    }
}
