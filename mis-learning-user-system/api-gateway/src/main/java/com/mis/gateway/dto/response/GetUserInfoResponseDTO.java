package com.mis.gateway.dto.response;

import lombok.Data;

/**
 * 单用户详情查询 REST 响应DTO
 */
@Data
public class GetUserInfoResponseDTO {

  /** 用户ID */
  private Long userId;

  /** 用户名 */
  private String username;

  /** 邮箱 */
  private String email;
}
