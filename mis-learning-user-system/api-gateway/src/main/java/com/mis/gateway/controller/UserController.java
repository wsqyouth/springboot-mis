package com.mis.gateway.controller;

import com.mis.api.user.v1.DeleteUserParams;
import com.mis.api.user.v1.GetUserInfoParams;
import com.mis.api.user.v1.ListUsersParams;
import com.mis.api.user.v1.UserServiceGrpc;
import com.mis.gateway.converter.UserGatewayConverter;
import com.mis.gateway.dto.request.LoginUserRequestDTO;
import com.mis.gateway.dto.request.RegisterUserRequestDTO;
import com.mis.gateway.dto.response.DeleteUserResponseDTO;
import com.mis.gateway.dto.response.GetUserInfoResponseDTO;
import com.mis.gateway.dto.response.ListUsersResponseDTO;
import com.mis.gateway.dto.response.LoginUserResponseDTO;
import com.mis.gateway.dto.response.RegisterUserResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户REST网关Controller — 对外HTTP接口入口
 *
 * <p>架构说明（对应PRD第5章API网关模块）：
 * 本Controller是HTTP→gRPC链路的第一层：
 * 外部curl/Postman → @RestController接收REST请求
 *   → UserGatewayConverter转为PB请求对象
 *   → UserServiceBlockingStub发起gRPC调用到user-server
 *   → 接收PB响应
 *   → UserGatewayConverter转为REST DTO
 *   → 返回JSON响应
 *
 * <p>注解说明：
 * @RestController = @Controller + @ResponseBody
 *   自动将返回值序列化为JSON（Jackson），无需手动写ObjectMapper
 * @RequestMapping("/api/v1/user")：基础路径前缀，所有方法路径叠加此前缀
 * @RequiredArgsConstructor：自动生成构造函数，注入两个final字段
 * @Slf4j：Lombok自动生成log字段，公司原生日志规范
 *
 * <p>重要：Controller不写任何业务逻辑，只做参数接收、Converter转换、RPC调用、结果返回
 * 这是公司强制分层规范，业务逻辑全部在user-server的Service层实现
 *
 * <p>对应公司生产：AccountController / TodoController 完全一致的注解风格和写法
 */
@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
@Slf4j
public class UserController {

  /**
   * Spring自动注入的gRPC BlockingStub客户端
   *
   * <p>来源：GrpcClientConfig.userServiceBlockingStub() @Bean方法
   * 原理：Spring IoC容器启动时创建此Bean，@RequiredArgsConstructor通过构造器注入
   * 用法：直接调用.registerUser()/.getUserInfo()等方法发起RPC，同步等待响应
   *
   * <p>对应公司生产：网关Controller中注入下游BlockingStub的完全一致写法
   */
  private final UserServiceGrpc.UserServiceBlockingStub userServiceBlockingStub;

  /**
   * 网关层Converter：REST DTO ↔ PB协议对象转换
   *
   * <p>来源：MapStruct编译期生成UserGatewayConverterImpl，Spring自动注册为Bean
   */
  private final UserGatewayConverter userGatewayConverter;

  /**
   * 用户注册接口
   *
   * <p>HTTP: POST /api/v1/user/register
   * 请求体：{"username":"cooper","email":"cooper@mis.com","password":"123456"}
   * 响应体：{"userId":1}
   *
   * <p>链路说明（对应PRD第9章gRPC全链路流转原理，注册接口版本）：
   * 1. @RequestBody：Spring MVC自动将请求体JSON反序列化为RegisterUserRequestDTO
   * 2. Converter将DTO转为RegisterUserParams PB请求对象（禁止Controller手动set字段）
   * 3. BlockingStub.registerUser()：gRPC框架将PB序列化为二进制流，发送到user-server:9090
   * 4. user-server gRPC框架自动反序列化 → Controller → Service → DB → PB响应
   * 5. 网关接收PB响应，Converter转为RegisterUserResponseDTO返回
   */
  @PostMapping("/register")
  public RegisterUserResponseDTO register(@RequestBody RegisterUserRequestDTO request) {
    log.info("user register request, email:{}", request.getEmail());

    // 1. REST DTO → PB请求（Converter转换，禁止手动set，公司强制规范）
    var pbRequest = userGatewayConverter.toRegisterUserParams(request);

    // 2. 调用下游gRPC服务（公司Stub调用写法，BlockingStub同步等待响应）
    var pbResponse = userServiceBlockingStub.registerUser(pbRequest);

    // 3. PB响应 → REST响应DTO返回前端
    return userGatewayConverter.toRegisterUserResponse(pbResponse);
  }

  /**
   * 用户登录接口
   *
   * <p>HTTP: POST /api/v1/user/login
   * 请求体：{"email":"cooper@mis.com","password":"123456"}
   * 响应体：{"userId":1,"username":"cooper"}
   */
  @PostMapping("/login")
  public LoginUserResponseDTO login(@RequestBody LoginUserRequestDTO request) {
    log.info("user login request, email:{}", request.getEmail());

    // DTO → PB请求（Converter转换）
    var pbRequest = userGatewayConverter.toLoginUserParams(request);

    // 调用下游gRPC
    var pbResponse = userServiceBlockingStub.loginUser(pbRequest);

    // PB响应 → DTO
    return userGatewayConverter.toLoginUserResponse(pbResponse);
  }

  /**
   * 单用户详情查询接口
   *
   * <p>HTTP: GET /api/v1/user/{userId}
   * 响应体：{"userId":1,"username":"cooper","email":"cooper@mis.com"}
   *
   * <p>说明：
   * 简单请求无需Converter（只有一个路径参数），直接newBuilder().build()构建PB请求
   * 这是公司Controller层对简单请求的标准写法：直接PB Builder，无需DTO
   * 对标公司 getUserInfo / getTodo 接口写法
   */
  @GetMapping("/{userId}")
  public GetUserInfoResponseDTO getUserInfo(@PathVariable Long userId) {
    log.info("get user info, userId:{}", userId);

    // 简单请求直接PB建造者模式（无需DTO→PB Converter，公司原生写法）
    var pbRequest = GetUserInfoParams.newBuilder().setUserId(userId).build();
    var pbResponse = userServiceBlockingStub.getUserInfo(pbRequest);

    return userGatewayConverter.toGetUserInfoResponse(pbResponse);
  }

  /**
   * 用户列表分页查询接口
   *
   * <p>HTTP: GET /api/v1/user/list?pageNum=1&pageSize=10
   * 响应体：{"users":[...],"pagination":{"total":100,"pageNum":1,"pageSize":10}}
   */
  @GetMapping("/list")
  public ListUsersResponseDTO listUsers(
      @RequestParam(defaultValue = "1") int pageNum,
      @RequestParam(defaultValue = "10") int pageSize) {
    log.info("list users, pageNum:{}, pageSize:{}", pageNum, pageSize);

    // 分页参数直接PB建造者模式构建请求
    var pbRequest =
        ListUsersParams.newBuilder().setPageNum(pageNum).setPageSize(pageSize).build();
    var pbResponse = userServiceBlockingStub.listUsers(pbRequest);

    return userGatewayConverter.toListUsersResponse(pbResponse);
  }

  /**
   * 用户删除接口
   *
   * <p>HTTP: DELETE /api/v1/user/{userId}
   * 响应体：{"success":true}
   *
   * <p>说明：
   * 完全对标公司 deleteAccount 接口完整链路写法
   * 1. @PathVariable提取路径参数userId
   * 2. newBuilder().setUserId().build()构建PB请求
   * 3. BlockingStub调用下游deleteUser gRPC方法
   * 4. Converter转DTO返回
   *
   * <p>对标公司生产：deleteAccount接口1:1复刻
   */
  @DeleteMapping("/{userId}")
  public DeleteUserResponseDTO deleteUser(@PathVariable Long userId) {
    log.info("delete user, userId:{}", userId);

    // 公司原生newBuilder().build()建造者模式构建不可变PB请求对象
    var pbRequest = DeleteUserParams.newBuilder().setUserId(userId).build();

    // 调用下游gRPC服务，完全公司Stub调用写法，对标deleteAccount链路
    var pbResponse = userServiceBlockingStub.deleteUser(pbRequest);

    // PB响应转DTO返回（通过Converter，不手动get/set）
    return userGatewayConverter.toDeleteUserResponse(pbResponse);
  }
}
