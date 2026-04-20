package com.mis.svc.user.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户数据库实体（MyBatis对应H2内存库表结构）
 *
 * <p>说明：
 * 1. Entity层是数据库模型，只在user-server内部使用
 * 2. 严格禁止将Entity暴露给api-gateway或对外REST接口
 * 3. Entity ↔ PB协议对象 的转换全部通过 UserServerConverter（MapStruct）完成
 * 4. @Data = @Getter + @Setter + @ToString + @EqualsAndHashCode，Lombok自动生成
 * 5. @Builder：提供建造者模式创建Entity，Service层用法：User.builder().email(...).build()
 * 6. @NoArgsConstructor + @AllArgsConstructor：MyBatis反射需要无参构造，Builder需要全参构造
 *
 * <p>对应公司生产：TodoEntity / AccountEntity 同款写法
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

  /** 用户唯一ID，H2自动递增主键，对应表字段 id */
  private Long id;

  /** 用户名，对应表字段 username */
  private String username;

  /** 邮箱，全局唯一，对应表字段 email */
  private String email;

  /** 密码（MD5加密存储），对应表字段 password */
  private String password;

  /**
   * 逻辑删除标志，0=正常，1=已删除
   *
   * <p>说明：公司标准逻辑删除设计，不物理删除数据
   * 查询时过滤 deleted=0 的记录，删除时只更新此字段为1
   */
  private Integer deleted;
}
