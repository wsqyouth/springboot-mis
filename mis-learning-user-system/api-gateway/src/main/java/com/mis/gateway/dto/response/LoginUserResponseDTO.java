package com.mis.gateway.dto.response;

import lombok.Data;

/**
 * 用户登录 REST 响应DTO
 */
@Data
public class LoginUserResponseDTO {

  /** 登录成功的用户ID */
  private Long userId;

  /** 用户名 */
  private String username;
}
