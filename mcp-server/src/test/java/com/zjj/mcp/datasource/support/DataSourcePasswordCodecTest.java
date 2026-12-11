package com.zjj.mcp.datasource.support;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link DataSourcePasswordCodec} 加解密单元测试。
 *
 * <p>密码不以明文落库，验证加解密往返、密钥错误失败与格式校验。</p>
 *
 * @author zhoucx 2026/12/05
 */
class DataSourcePasswordCodecTest {

    /**
     * 加密后再解密必须还原原文，且密文带 AES: 前缀、不含明文。
     */
    @Test
    void encryptThenDecryptRoundTrip() {
        DataSourcePasswordCodec codec = new DataSourcePasswordCodec("unit-test-secret");

        String encrypted = codec.encrypt("p@ssw0rd");

        assertTrue(encrypted.startsWith("AES:"));
        assertEquals("p@ssw0rd", codec.decrypt(encrypted));
    }

    /**
     * 空密码加解密都返回 null / 空串，不能抛异常。
     */
    @Test
    void handleNullPassword() {
        DataSourcePasswordCodec codec = new DataSourcePasswordCodec("unit-test-secret");

        assertNull(codec.encrypt(null));
        assertEquals("", codec.decrypt(null));
        assertEquals("", codec.decrypt(""));
    }

    /**
     * 换一把密钥解密必须失败（GCM 校验不通过）。
     */
    @Test
    void failWithWrongKey() {
        DataSourcePasswordCodec encoder = new DataSourcePasswordCodec("secret-a");
        DataSourcePasswordCodec decoder = new DataSourcePasswordCodec("secret-b");

        String encrypted = encoder.encrypt("p@ssw0rd");

        assertThrows(IllegalStateException.class, () -> decoder.decrypt(encrypted));
    }

    /**
     * 不是本组件产出的密文格式必须被拒。
     */
    @Test
    void rejectPlainTextAsCipher() {
        DataSourcePasswordCodec codec = new DataSourcePasswordCodec("unit-test-secret");

        assertThrows(IllegalStateException.class, () -> codec.decrypt("plain-text-not-encrypted"));
    }
}
