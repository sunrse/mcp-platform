package com.zjj.mcp.datasource.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * 外部数据源密码编解码组件。
 *
 * <p>数据源密码不以明文落库：用环境变量提供的密钥做 AES-GCM 加密后再存 password_encrypted。
 * 每次加密随机生成 12 字节 IV，和密文一起 Base64 存储，格式 {@code AES:<iv>:<cipherText>}。</p>
 *
 * @author zhoucx 2026/12/05
 */
@Component
public class DataSourcePasswordCodec {

    private static final String AES_PREFIX = "AES:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BIT = 128;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] aesKey;

    /**
     * 用密钥初始化编解码器。
     *
     * @param secret 数据源密码加密密钥
     */
    public DataSourcePasswordCodec(@Value("${mcp.platform.external-datasource.secret}") String secret) {
        this.aesKey = buildAesKey(secret);
    }

    /**
     * 加密数据源密码。
     *
     * @param password 数据库明文密码
     * @return 带格式前缀的密文，入参为空时返回 null
     */
    public String encrypt(String password) {
        if (password == null) {
            return null;
        }
        try {
            // 1、每次加密都随机生成 IV，避免 GCM 重用 nonce。
            byte[] iv = new byte[IV_LENGTH];
            RANDOM.nextBytes(iv);

            // 2、用随机 IV 做 AES-GCM 加密。
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey, "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BIT, iv));
            byte[] cipherText = cipher.doFinal(password.getBytes(StandardCharsets.UTF_8));

            // 3、IV 与密文一起 Base64 存储。
            Base64.Encoder encoder = Base64.getEncoder();
            return AES_PREFIX + encoder.encodeToString(iv) + ":" + encoder.encodeToString(cipherText);
        } catch (Exception exception) {
            throw new IllegalStateException("数据源密码加密失败", exception);
        }
    }

    /**
     * 解密数据源密码。
     *
     * @param encryptedPassword 数据库中存储的密码密文
     * @return 数据库明文密码
     */
    public String decrypt(String encryptedPassword) {
        if (encryptedPassword == null || encryptedPassword.isEmpty()) {
            return "";
        }
        if (!encryptedPassword.startsWith(AES_PREFIX)) {
            throw new IllegalStateException("数据源密码密文格式不正确，请重新填写密码后保存");
        }
        try {
            // 1、拆出 IV 与密文。
            String body = encryptedPassword.substring(AES_PREFIX.length());
            int separatorIndex = body.indexOf(':');
            if (separatorIndex < 0) {
                throw new IllegalStateException("数据源密码密文格式不正确，请重新填写密码后保存");
            }
            byte[] iv = Base64.getDecoder().decode(body.substring(0, separatorIndex));
            byte[] cipherText = Base64.getDecoder().decode(body.substring(separatorIndex + 1));

            // 2、用同样的 IV 解密。
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BIT, iv));
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("数据源密码无法解密，请重新填写密码后保存", exception);
        }
    }

    /**
     * 根据密钥生成固定长度的 AES 密钥。
     *
     * @param secret 密钥
     * @return 16 字节 AES 密钥
     */
    private byte[] buildAesKey(String secret) {
        try {
            byte[] source = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(source);
            return Arrays.copyOf(digest, 16);
        } catch (Exception exception) {
            throw new IllegalStateException("初始化数据源密码加密器失败", exception);
        }
    }
}
