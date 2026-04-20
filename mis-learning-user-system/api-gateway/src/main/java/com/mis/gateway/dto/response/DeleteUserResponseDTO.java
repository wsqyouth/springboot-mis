package com.mis.gateway.dto.response;

import lombok.Data;

/**
 * 用户删除 REST 响应DTO
 */
@Data
public class DeleteUserResponseDTO {

  /** 是否删除成功 */
  private Boolean success;
}
