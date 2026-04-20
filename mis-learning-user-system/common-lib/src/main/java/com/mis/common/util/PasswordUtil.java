package com.mis.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 公司公共密码工具类
 *
 * <p>说明：
 * 1. 封装MD5摘要算法，供user-server的Service层调用
 * 2. 使用Spring自带的DigestUtils同样可以，此处独立封装对标公司common-lib工具类风格
 * 3. 生产环境应使用BCrypt等慢哈希算法，此处为学习项目使用MD5演示流程
 *
 * <p>对应公司生产：mis-lib-common 中的各类工具类
 */
public class PasswordUtil {

  private PasswordUtil() {
    // 工具类禁止实例化，公司原生规范
  }

  /**
   * MD5加密密码
   *
   * @param rawPassword 原始明文密码
   * @return 32位小写十六进制MD5摘要字符串
   */
  public static String md5Encrypt(String rawPassword) {
    try {
      var digest = MessageDigest.getInstance("MD5");
      var hashBytes = digest.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
      var sb = new StringBuilder();
      for (byte b : hashBytes) {
        sb.append(String.format("%02x", b));
      }
      return sb.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new RuntimeException("MD5算法不可用", e);
    }
  }
}
