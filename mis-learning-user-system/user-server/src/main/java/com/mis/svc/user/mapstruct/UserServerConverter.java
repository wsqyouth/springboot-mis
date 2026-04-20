package com.mis.svc.user.mapstruct;

import com.mis.api.user.v1.GetUserInfoResult;
import com.mis.api.user.v1.LoginUserResult;
import com.mis.api.user.v1.RegisterUserParams;
import com.mis.api.user.v1.RegisterUserResult;
import com.mis.api.user.v1.UserInfoItem;
import com.mis.common.converter.BaseConverter;
import com.mis.svc.user.entity.User;
import java.util.List;
import org.mapstruct.CollectionMappingStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValueCheckStrategy;
import org.mapstruct.ReportingPolicy;

/**
 * user-server 内部Converter — PB协议对象 ↔ 数据库Entity 转换器
 *
 * <p>MapStruct核心原理说明：
 * 1. 你只需声明接口和转换方法签名，不写任何实现代码
 * 2. MapStruct的annotationProcessor在编译期自动生成 UserServerConverterImpl.java
 *    实现类内部自动生成全部 get/set 赋值逻辑
 * 3. Spring自动扫描生成的Impl类（因为componentModel=SPRING），注册为Bean
 * 4. Controller/Service通过@RequiredArgsConstructor直接注入此接口使用
 * 5. 完全对应你公司 AccountConverter / TodoConverter 的原理和写法
 *
 * <p>@Mapper注解参数说明（公司标准配置，一字不改）：
 * - componentModel = SPRING：生成的Impl类加@Component注解，纳入Spring IoC管理
 * - collectionMappingStrategy = ADDER_PREFERRED：集合转换优先使用adder方法
 *   （PB的repeated字段通过addXxx方法填充，此配置让MapStruct自动使用addXxx而非setter）
 * - nullValueCheckStrategy = ALWAYS：转换时对每个字段都做null检查，防止NPE
 * - unmappedTargetPolicy = WARN：目标对象有字段未被映射时打印WARN日志（不报错）
 * - unmappedSourcePolicy = WARN：源对象有字段未被使用时打印WARN日志（不报错）
 *
 * <p>对应公司生产：AccountConverter / TodoConverter 完全一致的@Mapper注解配置
 */
@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED,
    nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
    unmappedTargetPolicy = ReportingPolicy.WARN,
    unmappedSourcePolicy = ReportingPolicy.WARN)
public interface UserServerConverter extends BaseConverter {

  /**
   * RegisterUserParams(PB) → User(Entity)
   *
   * <p>说明：
   * PB对象字段通过 getXxx() 访问，Entity字段通过 setXxx() 写入
   * MapStruct自动按字段名匹配（username→username, email→email, password→password）
   * id/deleted字段在PB中不存在，MapStruct忽略（unmappedTargetPolicy=WARN仅打印警告）
   */
  User paramsToEntity(RegisterUserParams params);

  /**
   * User(Entity) → RegisterUserResult(PB)
   *
   * <p>说明：
   * PB对象是不可变对象，MapStruct对PB的写入通过Builder模式完成（自动调用newBuilder()）
   * Entity的 id → PB的 userId 字段名不同，使用@Mapping显式映射
   */
  @Mapping(source = "id", target = "userId")
  RegisterUserResult entityToRegisterResult(User user);

  /**
   * User(Entity) → LoginUserResult(PB)
   *
   * <p>id → userId 字段名映射
   */
  @Mapping(source = "id", target = "userId")
  LoginUserResult entityToLoginResult(User user);

  /**
   * User(Entity) → GetUserInfoResult(PB)
   *
   * <p>id → userId 字段名映射
   */
  @Mapping(source = "id", target = "userId")
  GetUserInfoResult entityToGetUserResult(User user);

  /**
   * User(Entity) → UserInfoItem(PB)
   *
   * <p>用于列表查询：每个User实体转换为ListUsersResult.users中的一个UserInfoItem
   * id → userId 字段名映射
   */
  @Mapping(source = "id", target = "userId")
  UserInfoItem entityToUserInfoItem(User user);

  /**
   * List&lt;User&gt;(Entity) → List&lt;UserInfoItem&gt;(PB)
   *
   * <p>说明：
   * MapStruct自动将 entityToUserInfoItem(User) 方法复用，生成批量转换实现
   * 无需手动写 for循环 或 stream().map()
   */
  List<UserInfoItem> entityListToUserInfoItemList(List<User> users);
}
