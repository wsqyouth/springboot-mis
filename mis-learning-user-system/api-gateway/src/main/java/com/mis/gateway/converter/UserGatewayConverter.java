package com.mis.gateway.converter;

import com.mis.api.user.v1.DeleteUserResult;
import com.mis.api.user.v1.GetUserInfoResult;
import com.mis.api.user.v1.ListUsersResult;
import com.mis.api.user.v1.LoginUserParams;
import com.mis.api.user.v1.LoginUserResult;
import com.mis.api.user.v1.PaginationResponse;
import com.mis.api.user.v1.RegisterUserParams;
import com.mis.api.user.v1.RegisterUserResult;
import com.mis.api.user.v1.UserInfoItem;
import com.mis.common.converter.BaseConverter;
import com.mis.gateway.dto.request.LoginUserRequestDTO;
import com.mis.gateway.dto.request.RegisterUserRequestDTO;
import com.mis.gateway.dto.response.DeleteUserResponseDTO;
import com.mis.gateway.dto.response.GetUserInfoResponseDTO;
import com.mis.gateway.dto.response.ListUsersResponseDTO;
import com.mis.gateway.dto.response.LoginUserResponseDTO;
import com.mis.gateway.dto.response.RegisterUserResponseDTO;
import java.util.List;
import org.mapstruct.CollectionMappingStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.NullValueCheckStrategy;
import org.mapstruct.ReportingPolicy;

/**
 * api-gateway 网关层Converter — REST DTO ↔ PB协议对象 转换器
 *
 * <p>职责说明（公司网关Converter分层规范）：
 * 1. 上行转换：外部REST请求DTO → 下游gRPC PB请求对象
 *    Controller 接收DTO → Converter → PB → BlockingStub发起RPC
 * 2. 下行转换：下游gRPC PB响应对象 → 对外REST响应DTO
 *    BlockingStub接收PB响应 → Converter → DTO → REST返回前端
 *
 * <p>MapStruct编译期生成原理：
 * 编译时自动生成 UserGatewayConverterImpl.java，包含所有接口方法的实现代码
 * Spring容器启动时加载此Impl Bean，Controller通过@RequiredArgsConstructor注入接口使用
 *
 * <p>@Mapper注解配置（公司标准配置，1:1对标公司AccountConverter，一字不改）：
 * - componentModel = SPRING：生成的Impl加@Component，纳入Spring IoC管理
 * - collectionMappingStrategy = ADDER_PREFERRED：PB repeated字段使用addXxx方法填充
 * - nullValueCheckStrategy = ALWAYS：每个字段赋值前检查null
 * - unmappedTargetPolicy = WARN：目标有未映射字段时打印WARNING（不报编译错误）
 * - unmappedSourcePolicy = WARN：源有未使用字段时打印WARNING
 *
 * <p>对应公司生产：AccountConverter / TodoConverter 完全一致的@Mapper注解配置
 */
@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED,
    nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
    unmappedTargetPolicy = ReportingPolicy.WARN,
    unmappedSourcePolicy = ReportingPolicy.WARN)
public interface UserGatewayConverter extends BaseConverter {

  // ============================================================
  // 上行转换：REST请求DTO → gRPC PB请求对象
  // ============================================================

  /**
   * 注册请求DTO → RegisterUserParams PB
   *
   * <p>MapStruct自动按字段名匹配：username/email/password 完全对应，无需@Mapping
   */
  RegisterUserParams toRegisterUserParams(RegisterUserRequestDTO dto);

  /**
   * 登录请求DTO → LoginUserParams PB
   *
   * <p>email/password 字段名完全对应，MapStruct自动匹配
   */
  LoginUserParams toLoginUserParams(LoginUserRequestDTO dto);

  // ============================================================
  // 下行转换：gRPC PB响应对象 → REST响应DTO
  // ============================================================

  /**
   * RegisterUserResult PB → 注册响应DTO
   *
   * <p>PB字段 userId → DTO字段 userId，字段名一致自动映射
   */
  RegisterUserResponseDTO toRegisterUserResponse(RegisterUserResult result);

  /**
   * LoginUserResult PB → 登录响应DTO
   *
   * <p>userId/username 字段名一致，自动映射
   */
  LoginUserResponseDTO toLoginUserResponse(LoginUserResult result);

  /**
   * GetUserInfoResult PB → 单用户详情响应DTO
   *
   * <p>userId/username/email 字段名一致，自动映射
   */
  GetUserInfoResponseDTO toGetUserInfoResponse(GetUserInfoResult result);

  /**
   * UserInfoItem PB → ListUsersResponseDTO.UserItemDTO
   *
   * <p>列表中单个元素的转换方法，会被 toListUsersResponse 中的集合转换自动复用
   */
  ListUsersResponseDTO.UserItemDTO toUserItemDTO(UserInfoItem item);

  /**
   * List&lt;UserInfoItem&gt; PB → List&lt;UserItemDTO&gt;
   *
   * <p>MapStruct自动调用 toUserItemDTO 完成集合批量转换
   */
  List<ListUsersResponseDTO.UserItemDTO> toUserItemDTOList(List<UserInfoItem> items);

  /**
   * PaginationResponse PB → PaginationDTO
   *
   * <p>total/pageNum/pageSize 字段名一致，自动映射
   */
  ListUsersResponseDTO.PaginationDTO toPaginationDTO(PaginationResponse pagination);

  /**
   * ListUsersResult PB → 分页列表响应DTO
   *
   * <p>说明：
   * MapStruct支持嵌套对象自动转换，users(repeated PB) → List&lt;UserItemDTO&gt;
   * pagination(PB) → PaginationDTO 均自动调用上面声明的方法完成
   */
  ListUsersResponseDTO toListUsersResponse(ListUsersResult result);

  /**
   * DeleteUserResult PB → 删除响应DTO
   *
   * <p>success 字段名一致，自动映射
   */
  DeleteUserResponseDTO toDeleteUserResponse(DeleteUserResult result);
}
