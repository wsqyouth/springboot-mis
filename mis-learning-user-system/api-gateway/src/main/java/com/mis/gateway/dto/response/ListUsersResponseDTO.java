package com.mis.gateway.dto.response;

import java.util.List;
import lombok.Data;

/**
 * 用户列表分页查询 REST 响应DTO
 */
@Data
public class ListUsersResponseDTO {

  /** 用户列表 */
  private List<UserItemDTO> users;

  /** 分页信息 */
  private PaginationDTO pagination;

  /**
   * 用户列表单项DTO（内部静态类，对标公司嵌套DTO写法）
   */
  @Data
  public static class UserItemDTO {
    /** 用户ID */
    private Long userId;
    /** 用户名 */
    private String username;
    /** 邮箱 */
    private String email;
  }

  /**
   * 分页信息DTO（内部静态类）
   */
  @Data
  public static class PaginationDTO {
    /** 总记录数 */
    private Integer total;
    /** 当前页码 */
    private Integer pageNum;
    /** 每页条数 */
    private Integer pageSize;
  }
}
