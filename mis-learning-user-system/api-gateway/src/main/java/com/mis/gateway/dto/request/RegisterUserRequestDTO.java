package com.mis.gateway.dto.request;

import lombok.Data;

/**
 * 用户注册 REST 请求DTO（对外HTTP接口模型）
 *
 * <p>说明：
 * 1. DTO是对外REST接口的数据传输对象，只在api-gateway模块中存在
 * 2. 严格禁止将DTO对象传递到 user-server 内部，必须通过Converter转换为PB对象
 * 3. 公司三层模型隔离：REST DTO ↔ PB协议对象 ↔ 数据库Entity，禁止跨层直接传递
 * 4. @Data：Lombok自动生成getter/setter/toString等，POST请求体JSON反序列化需要setter
 *
 * <p>对应公司生产：AccountRequestDTO / TodoRequestDTO 同款写法
 */
@Data
public class RegisterUserRequestDTO {

  /** 用户名 */
  private String username;

  /** 邮箱（全局唯一，作为登录账号） */
  private String email;

  /** 明文密码（传输过程中应加密，学习项目简化） */
  private String password;
}
