package com.mis.svc.user.controller.grpc;

import com.mis.api.user.v1.DeleteUserParams;
import com.mis.api.user.v1.DeleteUserResult;
import com.mis.api.user.v1.GetUserInfoParams;
import com.mis.api.user.v1.GetUserInfoResult;
import com.mis.api.user.v1.ListUsersParams;
import com.mis.api.user.v1.ListUsersResult;
import com.mis.api.user.v1.LoginUserParams;
import com.mis.api.user.v1.LoginUserResult;
import com.mis.api.user.v1.PaginationResponse;
import com.mis.api.user.v1.RegisterUserParams;
import com.mis.api.user.v1.RegisterUserResult;
import com.mis.api.user.v1.UserServiceGrpc.UserServiceImplBase;
import com.mis.svc.user.mapstruct.UserServerConverter;
import com.mis.svc.user.service.UserService;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

/**
 * 用户gRPC服务控制器 — 纯gRPC服务端实现
 *
 * <p>架构说明（公司原生Envoy架构对应说明）：
 * 1. 本Controller是纯gRPC服务，完全感知不到HTTP/REST
 * 2. 公司生产架构：外部curl → Istio Envoy(HTTP转gRPC) → 本Controller
 * 3. 本学习项目：外部curl → api-gateway(Spring MVC) → gRPC Stub → 本Controller
 *    两种方式本Controller代码完全一致，差异仅在入口层（Envoy vs api-gateway）
 *
 * <p>注解说明：
 * @GrpcService：
 *   grpc-spring-boot-starter提供的核心注解
 *   作用：自动扫描此注解，将本类注册到gRPC服务器的ServiceRegistry
 *   原理：等价于手写 ServerBuilder.addService(new UserGrpcController())
 *   对应公司：所有gRPC服务端Controller使用此注解，完全一致
 *
 * @RequiredArgsConstructor：
 *   Lombok自动生成包含所有final字段的构造函数
 *   Spring通过构造器注入 UserService 和 UserServerConverter
 *   等价于：public UserGrpcController(UserService us, UserServerConverter usc) {...}
 *
 * @Slf4j：
 *   Lombok自动生成 private static final Logger log = LoggerFactory.getLogger(UserGrpcController.class)
 *   等同于Go项目 zap logger，公司原生日志规范
 *
 * <p>继承 UserServiceImplBase：
 *   protoc+grpc插件编译user.proto后自动生成此基类
 *   基类中每个rpc方法默认返回 UNIMPLEMENTED 错误
 *   我们Override具体方法实现业务逻辑，未实现的方法自动返回UNIMPLEMENTED
 *
 * <p>对应公司生产：AccountController / TodoController 完全一致的写法和注解
 */
@GrpcService
@RequiredArgsConstructor
@Slf4j
public class UserGrpcController extends UserServiceImplBase {

  // 业务Service，Controller只调用Service，不写任何业务逻辑（公司分层强制规范）
  private final UserService userService;

  // 内部 PB协议对象 ↔ Entity 转换器（MapStruct编译期生成实现类，Spring自动注入）
  private final UserServerConverter userServerConverter;

  /**
   * 用户注册gRPC接口实现
   *
   * <p>参数说明：
   * request：gRPC框架自动反序列化二进制流为RegisterUserParams PB对象
   *   （这就是你之前疑问"Params从哪来/谁填充的"——gRPC框架底层做的，业务无感知）
   * responseObserver：gRPC框架提供的响应流观察者，调用onNext写入响应数据，onCompleted结束
   *
   * <p>响应格式（公司标准固定写法，一字不改）：
   * responseObserver.onNext(result)：将PB响应对象写入响应流
   * responseObserver.onCompleted()：通知gRPC框架当前Unary调用已完成，可以关闭流
   * 两行缺一不可——onNext写数据，onCompleted关闭，少任何一步客户端会hang住
   *
   * <p>完全对标公司 TodoController.addTodo() 写法
   */
  @Override
  public void registerUser(
      RegisterUserParams request, StreamObserver<RegisterUserResult> responseObserver) {
    log.info("grpc register user, email:{}", request.getEmail());

    // 1. PB请求转内部Entity（Converter层转换，禁止Controller手动set字段）
    var user = userServerConverter.paramsToEntity(request);

    // 2. 调用业务Service执行注册逻辑（密码加密、唯一性校验、DB写入）
    var insertedUser = userService.register(user);

    // 3. Entity转PB响应（Converter层转换）
    var result = userServerConverter.entityToRegisterResult(insertedUser);

    // 4. 公司标准gRPC响应格式，固定两行，完全对标TodoController onNext+onCompleted写法
    responseObserver.onNext(result);
    responseObserver.onCompleted();
  }

  /**
   * 用户登录gRPC接口实现
   *
   * <p>完全对标公司Controller层：不写login业务逻辑，只做参数提取→Service调用→Converter转换→响应
   */
  @Override
  public void loginUser(
      LoginUserParams request, StreamObserver<LoginUserResult> responseObserver) {
    log.info("grpc login user, email:{}", request.getEmail());

    // Service层处理登录校验业务逻辑（密码加密比对、账号状态校验）
    var user = userService.login(request.getEmail(), request.getPassword());

    // Entity → LoginUserResult PB（Converter转换）
    var result = userServerConverter.entityToLoginResult(user);

    // 公司标准gRPC响应格式
    responseObserver.onNext(result);
    responseObserver.onCompleted();
  }

  /**
   * 单用户详情查询gRPC接口实现
   *
   * <p>完全对标公司 TodoController.getTodo() 写法
   */
  @Override
  public void getUserInfo(
      GetUserInfoParams request, StreamObserver<GetUserInfoResult> responseObserver) {
    log.info("grpc get user info, userId:{}", request.getUserId());

    // 直接调用Service，无业务逻辑在Controller层
    var user = userService.getById(request.getUserId());
    var result = userServerConverter.entityToGetUserResult(user);

    // 公司标准gRPC响应格式
    responseObserver.onNext(result);
    responseObserver.onCompleted();
  }

  /**
   * 用户列表分页查询gRPC接口实现
   *
   * <p>说明：
   * PaginationResponse 使用 newBuilder().build() 建造者模式构建不可变PB对象
   * 这是公司强制规范：PB对象只能通过Builder创建，无法直接new或set
   * ListUsersResult 同样通过 newBuilder() 构建，addAllUsers() 填充集合
   */
  @Override
  public void listUsers(
      ListUsersParams request, StreamObserver<ListUsersResult> responseObserver) {
    log.info("grpc list users, pageNum:{}, pageSize:{}", request.getPageNum(), request.getPageSize());

    // 查询用户列表和总数
    var users = userService.listUsers(request.getPageNum(), request.getPageSize());
    var total = userService.countAll();

    // 批量Entity → UserInfoItem PB（Converter自动处理集合转换）
    var userInfoItems = userServerConverter.entityListToUserInfoItemList(users);

    // 构建分页响应PB对象（newBuilder().build()建造者模式，公司强制规范）
    var pagination =
        PaginationResponse.newBuilder()
            .setTotal(total)
            .setPageNum(request.getPageNum())
            .setPageSize(request.getPageSize())
            .build();

    // 构建列表响应，addAllUsers填充repeated字段集合
    var result =
        ListUsersResult.newBuilder()
            .addAllUsers(userInfoItems)
            .setPagination(pagination)
            .build();

    // 公司标准gRPC响应格式
    responseObserver.onNext(result);
    responseObserver.onCompleted();
  }

  /**
   * 用户删除gRPC接口实现
   *
   * <p>完全对标公司 deleteAccount 接口完整链路写法
   * DeleteUserResult 直接通过 newBuilder().setSuccess(true).build() 构建简单响应
   */
  @Override
  public void deleteUser(
      DeleteUserParams request, StreamObserver<DeleteUserResult> responseObserver) {
    log.info("grpc delete user, userId:{}", request.getUserId());

    // 调用Service执行逻辑删除（不写任何删除逻辑在Controller层）
    userService.deleteById(request.getUserId());

    // 直接通过newBuilder构建删除成功响应（无需Converter，字段简单直接build）
    var result = DeleteUserResult.newBuilder().setSuccess(true).build();

    // 公司标准gRPC响应格式，完全一字不改
    responseObserver.onNext(result);
    responseObserver.onCompleted();
  }
}
