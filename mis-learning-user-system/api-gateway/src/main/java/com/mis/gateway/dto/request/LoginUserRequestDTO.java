package com.mis.gateway.dto.request;

import lombok.Data;

/**
 * 用户登录 REST 请求DTO
 *
 * <p>对应公司生产：LoginRequestDTO 同款写法
 */
@Data
public class LoginUserRequestDTO {

  /** 登录邮箱 */
  private String email;

  /** 明文密码 */
  private String password;
}
