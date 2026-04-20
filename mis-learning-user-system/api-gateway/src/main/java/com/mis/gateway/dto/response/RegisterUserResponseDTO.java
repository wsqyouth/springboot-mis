package com.mis.gateway.dto.response;

import lombok.Data;

/**
 * 用户注册 REST 响应DTO
 *
 * <p>说明：
 * 对外REST接口返回此DTO，不直接暴露PB对象给前端
 * PB响应 → DTO 通过 UserGatewayConverter 转换，禁止手动get/set
 */
@Data
public class RegisterUserResponseDTO {

  /** 注册成功后返回的用户ID */
  private Long userId;
}
