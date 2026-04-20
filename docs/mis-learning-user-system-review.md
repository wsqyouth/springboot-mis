# 企业级 SpringBoot gRPC 用户系统 — 项目复盘与进阶指南

> **项目路径**：`/Users/cooperswang/Documents/wsqyouth/springboot-mis/mis-learning-user-system/`
> **复盘日期**：2026-04-20
> **PRD 文档**：[企业级 SpringBoot gRPC 服务框架](./企业级%20SpringBoot%20gRPC%20服务框架.md)

---

## 一、项目概览

### 1.1 项目定位与目标

本项目是一个**完全对标 MoeGo 公司真实代码风格**的 Spring Boot + gRPC 账号管理学习项目。核心目标：

| 维度 | 目标 |
|------|------|
| **架构复刻** | 1:1 复刻公司 TodoServer/user-server 的四层分层、模型隔离、构建体系 |
| **编码风格** | 严格对齐公司 AccountController/TodoController 的注解组合、命名规范、日志风格 |
| **链路完整** | Proto 定义 → PB 编译 → gRPC Server → REST 网关 → gRPC Stub 调用，全链路可跑通 |
| **部署模拟** | Gradle 多模块构建 + Docker 容器化 + docker-compose 服务编排 |
| **学习导向** | 每个 Java 类、每个注解都保留详细中文注释，解释"为什么这样写"而非"这样写就行" |

**项目不追求生产可用**，追求的是：当你打开公司任何 Java 服务代码时，能立刻识别出每一行在做什么、为什么这样做。

### 1.2 整体架构图

```
┌─────────────────────────────────────────────────────────────────────┐
│                         外部客户端                                    │
│                    curl / Postman / 前端应用                         │
└─────────────────────────┬───────────────────────────────────────────┘
                          │ HTTP JSON (POST / GET / DELETE)
                          ▼
┌─────────────────────────────────────────────────────────────────────┐
│  api-gateway（Spring Boot REST 网关）                                │
│                                                                     │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │ UserController (@RestController)                              │  │
│  │  @PostMapping("/register")  @GetMapping("/{userId}")  ...     │  │
│  └──────┬────────────────────────────────────────┬───────────────┘  │
│         │ DTO→PB                                 │ PB→DTO            │
│         ▼                                        ▼                  │
│  ┌─────────────────────┐               ┌─────────────────────┐     │
│  │ UserGatewayConverter │               │ UserGatewayConverter │     │
│  │ (MapStruct, 编译期   │               │ (MapStruct, 编译期   │     │
│  │  自动生成 Impl)      │               │  自动生成 Impl)      │     │
│  └──────┬──────────────┘               └─────────────────────┘     │
│         │ RegisterUserParams PB (二进制)                             │
│         ▼                                                           │
│  ┌─────────────────────────────────────────────────────────────┐    │
│  │ UserServiceBlockingStub (gRPC 同步客户端)                    │    │
│  │ ManagedChannel → 127.0.0.1:9090 (user-server)               │    │
│  │ registerUser(pbRequest) → RegisterUserResult PB              │    │
│  └──────────────────────────┬──────────────────────────────────┘    │
└─────────────────────────────┼───────────────────────────────────────┘
                              │ gRPC 二进制流 (HTTP/2)
                              ▼
┌─────────────────────────────────────────────────────────────────────┐
│  user-server（Spring Boot gRPC 业务服务）                             │
│                                                                     │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │ UserGrpcController (@GrpcService, extends UserServiceImplBase)│  │
│  │  StreamObserver<RegisterUserResult> responseObserver          │  │
│  │  onNext(result) + onCompleted()  ← 公司标准固定写法            │  │
│  └──────┬────────────────────────────────────────┬───────────────┘  │
│         │ PB→Entity                             │ Entity→PB          │
│         ▼                                       ▼                    │
│  ┌─────────────────────┐             ┌─────────────────────┐        │
│  │ UserServerConverter  │             │ UserServerConverter  │        │
│  │ (MapStruct)          │             │ (MapStruct)          │        │
│  └──────┬──────────────┘             └─────────────────────┘        │
│         │ User Entity                                             │
│         ▼                                                         │
│  ┌─────────────────────────────────────────────────────────────┐    │
│  │ UserService (@Service)                                       │    │
│  │  邮箱唯一性校验 → MD5加密 → insert → 返回User                │    │
│  │  gRPC StatusRuntimeException 异常处理                         │    │
│  └──────┬──────────────────────────────────────────────────────┘    │
│         │ User Entity                                              │
│         ▼                                                         │
│  ┌─────────────────────────────────────────────────────────────┐    │
│  │ UserMapper (@Mapper, MyBatis 注解式 SQL)                     │    │
│  │  @Insert / @Select / @Update → H2 内存数据库                  │    │
│  └─────────────────────────────────────────────────────────────┘    │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```

**三层模型隔离示意**：

```
  外部世界              api-gateway              user-server              数据库
 ┌──────────┐     ┌───────────────┐      ┌──────────────────┐      ┌────────┐
 │ REST JSON │ ←→ │  DTO 对象层    │      │                  │      │        │
 │           │     │ RegisterUser  │      │  PB 协议对象层    │      │ Entity │
 │ {"email": │     │ RequestDTO    │ ←→  │ RegisterUser     │ ←→  │ User   │
 │  "xxx"}   │     │ ResponseDTO   │      │ Params (Proto)   │      │ (Java  │
 └──────────┘     └───────────────┘      │ RegisterUser     │      │  Bean) │
                                         │ Result  (Proto)   │      └────────┘
                                         └──────────────────┘

  MapStruct自动转换:  DTO ←→ PB   (UserGatewayConverter)
  MapStruct自动转换:  PB  ←→ Entity (UserServerConverter)
```

### 1.3 技术栈速查表

| 类别 | 技术 | 版本 | 在本项目中的角色 | 对应公司生产 |
|------|------|------|-----------------|-------------|
| **语言** | Java | 17 | 全部业务代码 | 公司 Java 服务主版本 |
| **框架** | Spring Boot | 3.2.5 | IoC/DI、自动装配、内嵌Tomcat | 公司所有 Java 服务基础框架 |
| **RPC** | gRPC | 1.62.x | 跨服务二进制通信 | 公司核心服务间通信协议 |
| **序列化** | Protobuf | proto3 | 接口定义 + 编解码 | 公司全量 API 协议标准 |
| **HTTP网关** | Spring MVC | 6.x | REST 入口（模拟Envoy角色） | 公司生产用 Istio Envoy 替代 |
| **持久层** | MyBatis | 3.5.x | 注解式SQL + H2内存库 | 公司 MySQL/PG 持久层 |
| **对象转换** | MapStruct | 1.5.x | 编译期 DTO↔PB↔Entity 转换 | 公司标准 Converter 规范 |
| **构建工具** | Gradle | 8.7 | 多模块构建 + 依赖管理 | 公司 Gradle + deps.json 体系 |
| **代码质量** | Spotless + SpotBugs | 6.25 / 6.0 | 格式化 + 静态分析 | 公司 CI 流水线必备 |
| **简化** | Lombok | 1.18.x | @Slf4j/@RequiredArgsConstructor/@Data | 公司全员标配 |
| **数据库** | H2 | 2.2.x | 内存库 + schema.sql 初始化 | 学习专用，生产用 MySQL/PG |
| **容器化** | Docker + Compose | - | 多服务编排部署 | 公司 Docker + K8s 生产环境 |

---

## 二、知识点实践清单

### 2.1 框架与中间件知识

#### 2.1.1 Spring Boot 3.x

本项目实践的核心 Spring 知识点：

| 知识点 | 项目中的体现 | 解决什么问题 |
|--------|------------|-------------|
| **IoC/DI（控制反转/依赖注入）** | `@Service`、`@Configuration`、`@Bean`，所有 Bean 通过 Spring 容器管理 | 解耦：Controller 不 new Service，Spring 自动注入 |
| **构造器注入** | `@RequiredArgsConstructor` + `private final` 字段组合 | 替代 `@Autowired` 字段注入，保证依赖不可变、利于测试 |
| **自动装配** | `mybatis-spring-boot-starter` 自动扫描 `@Mapper`、`grpc-spring-boot-starter` 自动注册 `@GrpcService` | 零配置启动，Spring Boot 根据 classpath 下的 jar 自动配置 |
| **多环境 Profile** | `application-dev.yml`、`application-test.yml`、`application-prod.yml`，`spring.profiles.active` 切换 | 一套代码多环境部署，dev 用本地 IP，prod 用容器名 |
| **@Value 配置注入** | `@Value("${grpc.user-server.address}")` 读取 yml 配置 | 外部化配置，不改代码改配置文件即可切换环境 |
| **内嵌 Web 服务器** | 无需部署 Tomcat，`bootRun` 直接启动 | 开发体验接近 Go 的 `go run` |

#### 2.1.2 gRPC 框架

| 知识点 | 项目中的体现 | 解决什么问题 |
|--------|------------|-------------|
| **Protobuf 协议定义** | `user.proto` 定义 5 个 rpc + 10 个 message | 语言无关的强类型 API 契约，比 JSON 更高效 |
| **protoc 编译** | `build.gradle` 中 `protobuf {}` 配置 → 自动生成 Java PB 类 | 开发者只写 .proto，框架自动生成序列化/反序列化代码 |
| **gRPC 服务端** | `@GrpcService` + 继承 `UserServiceImplBase` + `@Override` 方法 | 声明式定义 RPC 方法，框架自动处理 HTTP/2 传输、编解码 |
| **StreamObserver 模型** | `request`（自动反序列化的 PB）+ `responseObserver.onNext()/.onCompleted()` | gRPC 标准请求-响应模式，框架管理流的完整生命周期 |
| **BlockingStub 同步调用** | `api-gateway` 中注入 `UserServiceBlockingStub`，调用 `.registerUser(pbRequest)` 同步等待响应 | 网关层的同步调用模式，简单直接，线程阻塞直到响应返回 |
| **ManagedChannel** | `ManagedChannelBuilder.forAddress().usePlaintext().build()` | gRPC 底层 TCP 连接池，维护长连接，复用减少握手开销 |
| **gRPC 状态码** | `Status.ALREADY_EXISTS`、`Status.NOT_FOUND`、`Status.UNAUTHENTICATED` | 标准化的错误码体系，调用方能根据状态码做不同处理 |
| **Unary RPC** | 所有 5 个 rpc 都是 Unary（单请求→单响应） | 最简单的 RPC 模式，类比 HTTP 请求-响应 |

#### 2.1.3 MyBatis

| 知识点 | 项目中的体现 | 解决什么问题 |
|--------|------------|-------------|
| **注解式 SQL** | `@Select`/`@Insert`/`@Update` 直接在接口方法上写 SQL | 轻量级，无需 XML 映射文件，适合简单 CRUD |
| **@Mapper 自动扫描** | `mybatis-spring-boot-starter` 自动扫描 `@Mapper` 接口注册为 Bean | 不需要手动配置 `SqlSessionFactory` 和 `MapperScannerConfigurer` |
| **useGeneratedKeys** | `@Options(useGeneratedKeys=true, keyProperty="id")` | 插入后自动回填数据库自增主键到 Entity 的 `id` 字段 |
| **@Param 命名参数** | `selectByEmailAndPassword(@Param("email") String email, ...)` | 多参数方法中明确 SQL 占位符 `#{email}` 对应的 Java 参数 |
| **逻辑删除** | `deleted` 字段，查询条件 `WHERE deleted=0`，删除用 `UPDATE SET deleted=1` | 不物理删除数据，保留审计记录，公司标准规范 |
| **分页查询** | `LIMIT #{pageSize} OFFSET #{offset}` + Service 层计算 offset | 基础分页方案，offset = (pageNum-1) * pageSize |

#### 2.1.4 MapStruct

| 知识点 | 项目中的体现 | 解决什么问题 |
|--------|------------|-------------|
| **编译期代码生成** | 接口声明转换方法 → 编译时自动生成 `UserServerConverterImpl.java` | 运行时零反射开销，比 BeanUtils.copyProperties 性能高 10x+ |
| **SPRING componentModel** | `componentModel = MappingConstants.ComponentModel.SPRING` | 生成的 Impl 类带 `@Component`，自动纳入 Spring IoC 管理 |
| **ADDER_PREFERRED** | `collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED` | PB 的 `repeated` 字段通过 `addXxx()` 方法填充，避免创建空列表再 set |
| **字段名自动映射** | `RegisterUserParams.username` → `User.username` 自动匹配 | 字段名一致时零配置，MapStruct 按同名自动 get/set |
| **@Mapping 显式映射** | `@Mapping(source = "id", target = "userId")` | 字段名不同时显式指定映射关系 |
| **集合自动转换** | `List<User> → List<UserInfoItem>` 自动复用单个元素转换方法 | 无需手写 `stream().map()` 或 for 循环 |
| **嵌套对象转换** | `ListUsersResult` 内含 `repeated UserInfoItem` + `PaginationResponse` | MapStruct 自动递归调用已声明的方法完成嵌套转换 |
| **nullValueCheckStrategy** | `ALWAYS`：每个字段赋值前做 null 检查 | 防止将 null set 到 PB Builder 导致 NPE |

#### 2.1.5 Gradle 多模块构建

| 知识点 | 项目中的体现 | 解决什么问题 |
|--------|------------|-------------|
| **settings.gradle 子模块声明** | `include 'api-definitions', 'common-lib', 'user-server', 'api-gateway' | 告诉 Gradle 哪些目录是独立子项目 |
| **apply false 惰性声明** | `id 'org.springframework.boot' version '3.2.5' apply false` | 根项目声明插件版本，子模块按需 `apply plugin:` 引入 |
| **subprojects 通用配置** | 所有子模块共享 Java 17、UTF-8、Spotless、测试依赖 | 避免每个模块重复配置，一处修改全局生效 |
| **protobuf 插件** | `com.google.protobuf` 插件扫描 `.proto` 文件 → protoc 编译 | Proto 编译的 Gradle 集成，替代手动 protoc 命令行 |
| **项目间依赖** | `implementation project(':api-definitions')` | 多模块间代码共享，user-server 和 api-gateway 都依赖 PB 生成类 |
| **deps.json 思想** | 公司自研 Gradle 脚本读取 deps.json → git clone 拉取依赖模块 | 本项目用 `project(':xxx')` 模拟，但理解了公司的跨仓库依赖管理思想 |

#### 2.1.6 H2 内存数据库

| 知识点 | 项目中的体现 | 解决什么问题 |
|--------|------------|-------------|
| **schema.sql 自动初始化** | `spring.sql.init.mode=always` + `schema-h2.sql` 建表 | 应用启动时自动执行建表 SQL，零外部依赖即可运行 |
| **内存模式** | `jdbc:h2:mem:mis-user` | 数据存内存，应用关闭即销毁，无需管理数据库进程 |
| **H2 控制台** | `spring.h2.console.enabled=true` | 浏览器访问 `/h2-console` 直接查看内存库数据，调试利器 |

### 2.2 核心注解知识图谱

#### Spring 生态注解

| 注解 | 使用位置 | 解决什么问题 | 公司对标 |
|------|---------|-------------|---------|
| `@RestController` | `UserController` 类级 | `@Controller` + `@ResponseBody`，类内所有方法返回值自动序列化为 JSON | 公司网关层 Controller 标配 |
| `@RequestMapping("/api/v1/user")` | `UserController` 类级 | 基础路径前缀，方法路径叠加此前缀，统一 REST 路由 | 公司 REST API 版本化规范 |
| `@PostMapping("/register")` | 方法级 | 将 HTTP POST `/api/v1/user/register` 映射到 Java 方法 | 公司 REST 接口路由 |
| `@GetMapping("/{userId}")` | 方法级 | HTTP GET + 路径变量 `userId` | 公司查询接口标准 |
| `@DeleteMapping("/{userId}")` | 方法级 | HTTP DELETE + 路径变量 | 公司删除接口标准 |
| `@RequestBody` | 方法参数 | Spring MVC 自动将请求体 JSON 反序列化为 DTO 对象 | 公司 REST 请求体绑定 |
| `@PathVariable` | 方法参数 | 从 URL 路径 `{userId}` 提取参数值 | 公司 REST 路径参数提取 |
| `@RequestParam` | 方法参数 | 从 URL 查询参数 `?pageNum=1` 提取值 | 公司 REST 查询参数 |
| `@Service` | `UserService` 类级 | 声明为业务逻辑 Bean，Spring 自动扫描注册 | 公司 Service 层标准注解 |
| `@Configuration` | `GrpcClientConfig` 类级 | 声明为配置类，内部 `@Bean` 方法注册自定义 Bean | 公司配置类标准 |
| `@Bean` | `GrpcClientConfig` 方法级 | 方法返回值注册为 Spring Bean，交由容器管理生命周期 | 公司自定义 Bean 注册 |
| `@Value("${...}")` | 字段级 | 从 `application.yml` 读取配置值注入字段 | 公司外部化配置注入 |

#### gRPC 注解

| 注解/模式 | 使用位置 | 解决什么问题 | 公司对标 |
|----------|---------|-------------|---------|
| `@GrpcService` | `UserGrpcController` 类级 | `grpc-spring-boot-starter` 自动扫描注册为 gRPC 服务，等价于手动 `ServerBuilder.addService()` | 公司所有 gRPC Controller 标配 |
| `extends UserServiceImplBase` | `UserGrpcController` 类级 | protoc 编译 proto 自动生成的服务端抽象基类，Override 方法实现 RPC 逻辑 | 公司 gRPC 服务实现标准模式 |
| `@Override` | 每个 rpc 方法 | Java 编译器检查是否正确覆盖了基类方法（方法签名匹配） | 公司代码规范，IDE 自动生成 |

#### Lombok 注解

| 注解 | 使用位置 | 解决什么问题 | 公司对标 |
|------|---------|-------------|---------|
| `@Slf4j` | 类级 | 自动生成 `private static final Logger log = LoggerFactory.getLogger(Xxx.class)` | 公司全量使用，等同 Go zap |
| `@RequiredArgsConstructor` | 类级 | 自动生成包含所有 `final` 字段的构造函数 | 公司构造器注入标准写法 |
| `@Data` | DTO/Entity 类级 | 自动生成 getter/setter/toString/equals/hashCode | 公司 POJO 标配 |

#### MyBatis 注解

| 注解 | 使用位置 | 解决什么问题 | 公司对标 |
|------|---------|-------------|---------|
| `@Mapper` | `UserMapper` 接口级 | MyBatis 自动扫描注册为 Spring Bean | 公司 Mapper 层标准 |
| `@Select("SQL")` | 方法级 | 方法执行时运行 SQL 查询，结果自动映射为 Java 对象 | 公司注解式 MyBatis |
| `@Insert("SQL")` | 方法级 | 方法执行时运行 SQL 插入 | 同上 |
| `@Update("SQL")` | 方法级 | 方法执行时运行 SQL 更新 | 同上 |
| `@Options(useGeneratedKeys=true, keyProperty="id")` | 方法级 | 插入后回填数据库自增主键 | 公司主键回填标准 |
| `@Param("name")` | 方法参数 | 多参数时指定 SQL 中 `#{name}` 对应的 Java 参数 | 公司多参数绑定 |

#### MapStruct 注解

| 注解/参数 | 使用位置 | 解决什么问题 | 公司对标 |
|----------|---------|-------------|---------|
| `@Mapper(componentModel=SPRING, ...)` | Converter 接口级 | 编译期自动生成转换实现类，5 个参数是公司标准配置 | 公司 Converter 标准注解 |
| `collectionMappingStrategy = ADDER_PREFERRED` | `@Mapper` 参数 | PB repeated 字段使用 `addXxx()` 而非 `setList()` 填充 | 公司 PB 集合转换规范 |
| `nullValueCheckStrategy = ALWAYS` | `@Mapper` 参数 | 每个字段赋值前检查 null，防止 PB Builder NPE | 公司空值安全规范 |
| `unmappedTargetPolicy = WARN` | `@Mapper` 参数 | 目标有未映射字段时编译警告（不报错），保持灵活 | 公司宽严平衡策略 |
| `@Mapping(source="id", target="userId")` | 方法级 | 字段名不同时显式指定映射 | 公司 Entity↔PB 字段名不一致场景 |

### 2.3 设计模式与编码范式

#### 建造者模式（Builder Pattern）

**体现**：Protobuf 的 `newBuilder().setXxx().build()`

```java
// 项目中随处可见的 PB 对象构建
var pagination = PaginationResponse.newBuilder()
    .setTotal(total)
    .setPageNum(request.getPageNum())
    .setPageSize(request.getPageSize())
    .build();  // 调用 build() 后对象不可变

// 简单场景的一行写法
var pbRequest = GetUserInfoParams.newBuilder().setUserId(userId).build();
```

**解决的问题**：
- PB 对象是**不可变对象**（immutable），创建后无法修改
- Builder 模式提供链式 API，代码可读性强
- 编译期检查所有必填字段是否被设置（proto2 的 required 字段）

**公司对标**：所有 gRPC 服务的 PB 对象构建统一使用此模式，无一例外。

#### 观察者模式（Observer Pattern）

**体现**：gRPC 的 `StreamObserver<T>`

```java
@Override
public void registerUser(
    RegisterUserParams request,
    StreamObserver<RegisterUserResult> responseObserver) {
    
    // ... 业务逻辑 ...
    
    responseObserver.onNext(result);      // 通知观察者：响应数据就绪
    responseObserver.onCompleted();        // 通知观察者：流结束
}
```

**解决的问题**：
- gRPC 基于 HTTP/2 流，响应通过"观察者"回传，而非直接 return
- `onNext()` 可以调用多次（Streaming 场景），`onCompleted()` 标记结束
- 框架负责将响应序列化为二进制流写回客户端

**公司对标**：所有 gRPC 服务端 Controller 的每个 rpc 方法都遵循此模式。

#### 策略模式的思想（Strategy Pattern）

**体现**：MapStruct 编译期生成不同 Converter 实现

```java
// 同一个接口声明，编译期生成两个不同实现
public interface UserServerConverter { /* PB↔Entity */ }
public interface UserGatewayConverter { /* DTO↔PB */ }

// 编译后自动生成：
// UserServerConverterImpl  → 用于 user-server 内部
// UserGatewayConverterImpl → 用于 api-gateway 网关层
```

**解决的问题**：
- 不同层级需要不同的转换策略（Server 内部 PB↔Entity vs 网关层 DTO↔PB）
- 通过接口隔离，Controller 只依赖接口，不关心实现细节
- 编译期生成而非运行时反射，零性能开销

#### 构造器注入范式（Constructor Injection）

**体现**：`@RequiredArgsConstructor` + `private final` 字段

```java
@GrpcService
@RequiredArgsConstructor
@Slf4j
public class UserGrpcController extends UserServiceImplBase {
    private final UserService userService;           // final 字段
    private final UserServerConverter userServerConverter;  // final 字段
    // @RequiredArgsConstructor 自动生成：
    // public UserGrpcController(UserService userService, UserServerConverter converter) {
    //     this.userService = userService;
    //     this.userServerConverter = converter;
    // }
}
```

**解决的问题**：
- 依赖不可变（final），线程安全
- 依赖必填（构造器参数），启动时就暴露缺失依赖（而非运行时 NPE）
- 利于单元测试：直接 new Controller(mockService, mockConverter)，无需 Spring 容器

**公司对标**：公司 Java 服务**全面禁止** `@Autowired` 字段注入，全部使用构造器注入。

### 2.4 架构设计思想

#### 严格四层分层

```
Controller 层：只做转发 + Converter 调用 + 响应封装
    ↓ 调用
Service 层：业务逻辑（校验、计算、编排）
    ↓ 调用
Converter 层：对象转换（PB↔Entity / DTO↔PB）
    ↓ 转换结果给 Mapper
Mapper 层：数据库 CRUD（SQL 执行）
```

**解决的问题**：
- **职责单一**：每层只做一件事，改了需求能精准定位改哪里
- **可测试性**：Service 可以单独测（Mock Mapper），Controller 可以单独测（Mock Service）
- **可替换性**：换数据库只改 Mapper，换序列化协议只改 Converter
- **公司强制规范**：Controller 写业务逻辑 = Code Review 不通过

#### 三层模型隔离

```
外部世界看到的        网关层转换的          服务间传输的          数据库存储的
┌──────────┐     ┌──────────┐       ┌──────────┐       ┌──────────┐
│ REST DTO │ ←→  │ PB Proto │  ←→   │ PB Proto │  ←→   │ Entity   │
│          │     │          │       │          │       │          │
│ JSON 格式 │     │ 二进制格式 │       │ 二进制格式 │       │ Java Bean │
│ 面向前端   │     │ 面向协议   │       │ 面向服务间  │       │ 面向数据库 │
└──────────┘     └──────────┘       └──────────┘       └──────────┘
                  UserGateway       无需转换             UserServer
                  Converter                              Converter
```

**解决的问题**：
- **解耦**：PB message 增减字段不会影响前端 DTO，DTO 增减字段不会影响数据库 Entity
- **向前兼容**：Proto 新增字段用旧编号，旧客户端仍能正常通信
- **安全性**：数据库字段（如 `password`、`deleted`）不会直接暴露给前端
- **公司强制规范**：禁止跨层直接赋值，必须通过 Converter

#### 关注点分离

| 层 | 关注点 | 不应该做的事 |
|----|--------|------------|
| **api-gateway Controller** | HTTP 协议适配、DTO 定义、路由映射 | 不写业务校验、不直接操作数据库 |
| **user-server Controller** | gRPC 协议适配、PB 对象接收/响应 | 不写业务校验、不直接操作数据库 |
| **Service** | 业务逻辑（唯一性校验、密码加密、分页计算） | 不感知 HTTP/gRPC 传输协议、不写 SQL |
| **Converter** | 对象字段映射（Entity→PB、DTO→PB） | 不写业务逻辑、不访问数据库 |
| **Mapper** | SQL 执行（CRUD） | 不写业务逻辑、不做对象转换 |

---

## 三、架构合理性评估

### 3.1 架构优点（对公司实践的复刻程度）

#### ✅ 分层清晰度：★★★★★

- 4 层分层严格落地，Controller 无一行业务逻辑
- 每层的职责边界在代码注释中明确标注
- **公司复刻度**：结构与公司生产代码完全一致

#### ✅ 模型隔离严谨性：★★★★★

- REST DTO / PB Protocol / DB Entity 三套模型完全隔离
- 两套 Converter 分别负责 DTO↔PB 和 PB↔Entity
- 字段名不一致场景（`id` → `userId`）通过 `@Mapping` 显式映射
- **公司复刻度**：1:1 对标公司 AccountConverter 写法

#### ✅ 代码风格一致性：★★★★★

- 所有类统一使用 `@RequiredArgsConstructor` + `@Slf4j` 注解组合
- gRPC Controller 统一 `onNext() + onCompleted()` 响应格式
- PB 对象统一 `newBuilder().build()` 建造者模式
- `var` 局部变量、Java 8 流式语法风格统一
- **公司复刻度**：与公司代码 Review 标准完全对齐

#### ✅ 构建体系完整性：★★★★☆

- Gradle 多模块构建、插件惰性声明、subprojects 通用配置
- deps.json 思想还原（公司跨仓库依赖管理）
- Spotless + SpotBugs 代码质量工具集成
- 扣分点：deps.json 未真正对接公司自研 Gradle 脚本（无法做到，合理简化）

#### ✅ 部署方案完整性：★★★★☆

- 多阶段 Dockerfile（builder → JRE 运行镜像）
- docker-compose 双服务编排 + 内部网络 + 健康检查
- 多环境 yml 配置驱动（dev/test/prod）
- 扣分点：缺少 CI/CD 流水线配置（Jenkins/GitLab CI）

### 3.2 当前局限与不足（客观分析）

#### 🔴 严重缺失（影响正确性）

| 问题 | 影响 | 对标公司生产 |
|------|------|-------------|
| **无事务管理** | 多步写操作（如注册+初始化配置）无法保证原子性，异常时数据不一致 | 公司全量使用 `@Transactional` |
| **无参数校验框架** | 请求参数（空字符串、超长文本、非法邮箱格式）无校验，直接打到 Service/DB | 公司使用 `@Valid` + `@NotNull/@Size/@Email` |
| **密码用 MD5** | MD5 已被证明不安全，彩虹表可秒破 | 公司使用 BCrypt（慢哈希，抗彩虹表） |
| **无统一异常处理** | gRPC 端 `StatusRuntimeException` 和网关端 Spring 异常分别处理，风格不统一 | 公司有全局 gRPC ExceptionHandler + Spring @ControllerAdvice |

#### 🟡 明显不足（影响可维护性）

| 问题 | 影响 | 对标公司生产 |
|------|------|-------------|
| **无单元测试** | 无法保证重构不引入 Bug，CI 无测试覆盖率门禁 | 公司要求核心逻辑测试覆盖 ≥ 80% |
| **无集成测试** | 真实 gRPC 调用链路未经自动化验证 | 公司有 Testcontainers 集成测试 |
| **无接口文档** | 前端/测试人员不知道 API 格式，只能看代码猜 | 公司有 Swagger/OpenAPI 文档 |
| **无日志 TraceId** | 多服务调用链中无法串联日志，排查问题困难 | 公司有 MDC + TraceId 全链路追踪 |
| **无优雅停机** | Docker stop 时正在处理的请求可能中断 | 公司 Spring Boot 优雅停机配置 |

#### 🟢 轻微差距（不影响学习目标）

| 问题 | 影响 | 说明 |
|------|------|------|
| H2 vs MySQL SQL 方言差异 | `LIMIT/OFFSET` H2 和 MySQL 通用，但复杂 SQL 可能不同 | 学习阶段合理简化 |
| 硬编码服务发现 | 无 Nacos/Consul，但公司也是 K8s DNS/配置中心，本质相同 | 学习阶段合理简化 |
| 无 gRPC 拦截器 | 无 Metadata 传递、认证、限流 | 进阶内容，后续迭代 |
| 无 gRPC 健康检查 | 无标准 gRPC Health Checking | 生产必备，学习可选 |

### 3.3 架构决策记录（ADR）

#### ADR-1：为什么用 api-gateway 模拟而非真实 Envoy？

| 维度 | api-gateway 方案 | Envoy 方案 |
|------|-----------------|-----------|
| **学习价值** | 完整掌握 Spring REST + gRPC Stub 调用链路（Java 全栈能力） | 只能理解配置层面，看不到 Java 代码 |
| **代码量** | 多写一个网关模块，手写 REST→gRPC 转换 | 不写代码，只写 YAML 配置 |
| **调试难度** | Java 代码可断点、可日志、可单元测试 | Envoy 配置错误难排查 |
| **生产差距** | 需要理解"这段代码在 Envoy 架构中不需要" | 直接对标生产 |
| **决策** | **选择 api-gateway**，因为它让你理解 HTTP→gRPC 转换的每一行代码在做什么 | 后续进阶再补充 Envoy |

#### ADR-2：为什么用 MapStruct 而非手写 Converter？

| 维度 | MapStruct | 手写 Converter / BeanUtils |
|------|-----------|--------------------------|
| **性能** | 编译期生成代码，零反射，性能接近手写 | BeanUtils 反射复制，慢 10x+；手写繁琐 |
| **安全** | 编译期检查字段映射，拼写错误直接编译失败 | 手写可能漏字段；BeanUtils 静默忽略不匹配 |
| **维护** | 新增字段只需声明方法签名，编译自动更新 | 手写每个字段 get/set，改一个 message 要改 N 处 |
| **公司规范** | 公司全量使用 MapStruct，此为强制规范 | 禁止使用 BeanUtils.copyProperties |

#### ADR-3：为什么用注解式 MyBatis 而非 XML？

| 维度 | 注解式 | XML |
|------|--------|-----|
| **代码量** | SQL 和接口在同一文件，简单 CRUD 非常紧凑 | SQL 和接口分离，需维护 XML 文件 |
| **公司实践** | 公司简单查询用注解，复杂动态 SQL 用 XML | 两者并存，本项目只涉及简单场景 |
| **可维护性** | 简单 SQL 可读性好；复杂 JOIN 注解会很长 | 复杂 SQL 用 XML 更清晰 |
| **决策** | **本项目全量注解式**，因为业务简单，XML 反而增加文件管理成本 | 生产复杂项目应混合使用 |

---

## 四、新增接口开发 SOP

### 4.1 场景描述

**需求**：给 user-server 新增一个「更新用户信息」gRPC 接口，api-gateway 同步新增 REST 调用。

```
HTTP: PUT /api/v1/user/{userId}
请求体: {"username": "新名字", "email": "新邮箱"}
响应体: {"userId": 1, "username": "新名字", "email": "新邮箱"}
```

以下 10 步 SOP 完全覆盖公司新增接口的标准开发流程。

### 4.2 Step 1：Proto 层 — 新增 rpc + message

**文件**：`api-definitions/proto/user.proto`

```protobuf
// ========== service 中新增 rpc ==========
service UserService {
  // ... 已有的 5 个 rpc ...
  
  // 用户更新 — UpdateUserParams → UpdateUserResult
  rpc UpdateUser (UpdateUserParams) returns (UpdateUserResult);
}

// ========== 新增 message ==========

// 更新请求参数（公司Params命名规范）
message UpdateUserParams {
  int64  userId   = 1;
  string username = 2;
  string email    = 3;
}

// 更新响应结果（公司Result命名规范）
message UpdateUserResult {
  int64  userId   = 1;
  string username = 2;
  string email    = 3;
}
```

**要点**：
- message 命名遵循公司规范：请求 `XxxParams`，响应 `XxxResult`
- 字段编号从 1 开始递增，**永远不要复用已删除字段的编号**（Proto 向前兼容）
- `userId` 放在请求参数中，因为 REST 是 `PUT /{userId}` 路径参数

### 4.3 Step 2：编译 — 生成 PB 代码

```bash
./gradlew :api-definitions:generateProto
```

编译后自动生成：
- `UpdateUserParams.java` — 请求 PB 对象（带 `newBuilder()`）
- `UpdateUserResult.java` — 响应 PB 对象
- `UserServiceGrpc.java` — 更新后包含 `updateUser()` 方法

### 4.4 Step 3：user-server Mapper 层 — 新增 SQL

**文件**：`user-server/.../mapper/UserMapper.java`

```java
/**
 * 更新用户信息（只更新非null字段）
 */
@Update("<script>"
    + "UPDATE t_user SET deleted=0"
    + "<if test='username != null'>, username=#{username}</if>"
    + "<if test='email != null'>, email=#{email}</if>"
    + " WHERE id=#{id} AND deleted=0"
    + "</script>")
int updateByIdSelective(User user);
```

**要点**：
- `<script>` 标签启用 MyBatis 动态 SQL
- `<if test='xxx != null'>` 实现**选择性更新**：只更新非 null 字段
- `WHERE deleted=0` 确保不更新已删除用户
- 公司生产：复杂 SQL 建议拆到 XML 文件

### 4.5 Step 4：user-server Service 层 — 业务逻辑

**文件**：`user-server/.../service/UserService.java`

```java
/**
 * 更新用户信息
 *
 * 业务规则：
 * 1. 用户必须存在（否则 NOT_FOUND）
 * 2. 新邮箱不能被其他人占用（否则 ALREADY_EXISTS）
 */
public User update(Long userId, String username, String email) {
    log.info("update user, userId:{}, username:{}, email:{}", userId, username, email);

    // 1. 用户存在性校验
    var user = userMapper.selectById(userId);
    if (user == null) {
        throw new StatusRuntimeException(
            Status.NOT_FOUND.withDescription("用户不存在, userId: " + userId));
    }

    // 2. 邮箱唯一性校验（排除自身）
    if (email != null && !email.equals(user.getEmail())) {
        var exist = userMapper.selectByEmail(email);
        if (exist != null) {
            throw new StatusRuntimeException(
                Status.ALREADY_EXISTS.withDescription("邮箱已被使用: " + email));
        }
    }

    // 3. 更新
    var updateEntity = new User();
    updateEntity.setId(userId);
    updateEntity.setUsername(username);
    updateEntity.setEmail(email);
    userMapper.updateByIdSelective(updateEntity);

    // 4. 返回更新后的数据
    return userMapper.selectById(userId);
}
```

**要点**：
- **先查后改**：更新前先验证用户存在性和邮箱唯一性
- gRPC 异常使用 `StatusRuntimeException` + 语义化 Status Code
- Mapper 只执行 SQL，所有业务规则在 Service 层

### 4.6 Step 5：user-server Converter 层 — 新增转换方法

**文件**：`user-server/.../mapstruct/UserServerConverter.java`

```java
// 新增两个方法（接口只声明签名，MapStruct 编译期自动生成实现）

/**
 * UpdateUserParams(PB) → User(Entity)
 * userId → id 字段名映射
 */
@Mapping(source = "userId", target = "id")
User updateParamsToEntity(UpdateUserParams params);

/**
 * User(Entity) → UpdateUserResult(PB)
 * id → userId 字段名映射
 */
@Mapping(source = "id", target = "userId")
UpdateUserResult entityToUpdateResult(User user);
```

**要点**：
- 只声明方法签名，不写实现代码
- `@Mapping` 处理字段名不一致（`userId` ↔ `id`）
- 编译后自动生成 `updateParamsToEntity()` 和 `entityToUpdateResult()` 的实现

### 4.7 Step 6：user-server Controller 层 — gRPC 方法

**文件**：`user-server/.../controller/grpc/UserGrpcController.java`

```java
/**
 * 用户更新gRPC接口实现
 *
 * 完全对标公司 Controller 写法：
 * 1. @Override 覆盖基类方法
 * 2. Converter 转换 PB→Entity
 * 3. Service 调用业务逻辑
 * 4. Converter 转换 Entity→PB
 * 5. onNext + onCompleted 固定两行
 */
@Override
public void updateUser(
    UpdateUserParams request, StreamObserver<UpdateUserResult> responseObserver) {
    log.info("grpc update user, userId:{}", request.getUserId());

    // PB→Entity（Converter）
    var entity = userServerConverter.updateParamsToEntity(request);

    // 调用Service业务逻辑
    var updatedUser = userService.update(
        entity.getId(), entity.getUsername(), entity.getEmail());

    // Entity→PB（Converter）
    var result = userServerConverter.entityToUpdateResult(updatedUser);

    // 公司标准gRPC响应格式，固定两行
    responseObserver.onNext(result);
    responseObserver.onCompleted();
}
```

**要点**：
- **模式化**：每个 rpc 方法都是同一套流程，5 行业务 + 2 行响应
- 公司标准 `onNext() + onCompleted()` 固定写法，一字不改
- Controller 不写任何 `if/else` 业务判断

### 4.8 Step 7：api-gateway DTO 层 — 新增请求/响应

**文件**：`api-gateway/.../dto/request/UpdateUserRequestDTO.java`

```java
package com.mis.gateway.dto.request;

import lombok.Data;

/**
 * 更新用户请求DTO
 */
@Data
public class UpdateUserRequestDTO {
    private String username;
    private String email;
}
```

**文件**：`api-gateway/.../dto/response/UpdateUserResponseDTO.java`

```java
package com.mis.gateway.dto.response;

import lombok.Data;

/**
 * 更新用户响应DTO
 */
@Data
public class UpdateUserResponseDTO {
    private Long userId;
    private String username;
    private String email;
}
```

### 4.9 Step 8：api-gateway Converter 层 — 新增转换方法

**文件**：`api-gateway/.../converter/UserGatewayConverter.java`

```java
// ============================================================
// 新增转换方法（上行 + 下行）
// ============================================================

/**
 * 更新请求DTO → UpdateUserParams PB
 * username/email 字段名一致，自动映射
 */
UpdateUserParams toUpdateUserParams(UpdateUserRequestDTO dto);

/**
 * UpdateUserResult PB → 更新响应DTO
 * userId/username/email 字段名一致，自动映射
 */
UpdateUserResponseDTO toUpdateUserResponse(UpdateUserResult result);
```

**要点**：
- DTO 字段名和 PB 字段名一致时，无需 `@Mapping`，MapStruct 自动匹配
- `userId` 在 DTO 和 PB 中都是 `userId`，所以不用映射

### 4.10 Step 9：api-gateway Controller 层 — REST 接口

**文件**：`api-gateway/.../controller/UserController.java`

```java
/**
 * 用户更新接口
 *
 * HTTP: PUT /api/v1/user/{userId}
 * 请求体: {"username":"新名字","email":"新邮箱"}
 * 响应体: {"userId":1,"username":"新名字","email":"新邮箱"}
 *
 * 链路：PUT请求 → DTO → Converter → PB → BlockingStub → user-server
 *       → PB响应 → Converter → DTO → JSON响应
 */
@PutMapping("/{userId}")
public UpdateUserResponseDTO updateUser(
    @PathVariable Long userId,
    @RequestBody UpdateUserRequestDTO request) {
    log.info("update user, userId:{}, username:{}, email:{}", userId,
        request.getUsername(), request.getEmail());

    // 1. DTO → PB（Converter转换）
    var pbRequest = userGatewayConverter.toUpdateUserParams(request).toBuilder()
        .setUserId(userId)
        .build();

    // 2. 调用下游gRPC
    var pbResponse = userServiceBlockingStub.updateUser(pbRequest);

    // 3. PB → DTO
    return userGatewayConverter.toUpdateUserResponse(pbResponse);
}
```

**注意**：需要在 UserController 顶部 import 中新增 `@PutMapping`：

```java
import org.springframework.web.bind.annotation.PutMapping;
```

**要点**：
- `@PathVariable` 提取 `userId`，`@RequestBody` 反序列化请求体
- `toUpdateUserParams(request).toBuilder().setUserId(userId).build()`：先转 PB，再通过 toBuilder 追加路径参数
- Controller 只有 3 行：转换 → 调用 → 转换，无任何业务逻辑

### 4.11 Step 10：全链路验证

```bash
# 1. 先注册一个用户
curl -X POST http://localhost:8888/api/v1/user/register \
  -H "Content-Type: application/json" \
  -d '{"username":"cooper","email":"cooper@mis.com","password":"123456"}'
# 响应: {"userId":1}

# 2. 更新用户信息
curl -X PUT http://localhost:8888/api/v1/user/1 \
  -H "Content-Type: application/json" \
  -d '{"username":"cooper-updated","email":"new@mis.com"}'
# 响应: {"userId":1,"username":"cooper-updated","email":"new@mis.com"}

# 3. 验证更新结果
curl http://localhost:8888/api/v1/user/1
# 响应: {"userId":1,"username":"cooper-updated","email":"new@mis.com"}
```

### 4.12 开发 Checklist 速查表

每新增一个 RPC 接口，按此清单逐项勾选：

| 序号 | 步骤 | 文件 | 关键动作 |
|------|------|------|---------|
| 1 | Proto | `user.proto` | 新增 `rpc Xxx(XxxParams) returns (XxxResult)` + 两个 message |
| 2 | 编译 | 终端 | `./gradlew :api-definitions:generateProto` |
| 3 | Mapper | `UserMapper.java` | 新增 `@Select/@Insert/@Update` 方法 |
| 4 | Service | `UserService.java` | 新增业务方法 + `StatusRuntimeException` 异常处理 |
| 5 | Server Converter | `UserServerConverter.java` | 新增 `Params→Entity` + `Entity→Result` 转换方法 |
| 6 | Server Controller | `UserGrpcController.java` | `@Override` + Converter + Service + `onNext/onCompleted` |
| 7 | Gateway DTO | `request/XxxDTO.java` + `response/XxxDTO.java` | `@Data` POJO |
| 8 | Gateway Converter | `UserGatewayConverter.java` | 新增 `DTO→Params` + `Result→DTO` 转换方法 |
| 9 | Gateway Controller | `UserController.java` | `@XxxMapping` + Converter + BlockingStub |
| 10 | 验证 | 终端 | curl 测试全链路 |

---

## 五、向生产级迭代路线图

### 5.1 P0 必须补齐（安全与正确性）

#### 5.1.1 Spring 事务管理

**问题**：注册时"检查唯一→插入"两步操作，并发场景可能插入重复数据。

**方案**：
```java
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {
    private final UserMapper userMapper;

    @Transactional  // 加上事务，检查+插入在同一事务中
    public User register(User user) {
        var exist = userMapper.selectByEmail(user.getEmail());
        if (exist != null) {
            throw new StatusRuntimeException(
                Status.ALREADY_EXISTS.withDescription("邮箱已注册"));
        }
        user.setPassword(PasswordUtil.md5Encrypt(user.getPassword()));
        userMapper.insert(user);
        return user;
    }
}
```

**依赖**：Spring Boot 自带，无需额外引入。但需要注意：**gRPC 的 `StatusRuntimeException` 会导致事务回滚吗？** 答案是会的，因为它继承自 `RuntimeException`，Spring 默认对未捕获 RuntimeException 回滚。

**知识点**：`@Transactional` 的传播行为（`REQUIRED`/`REQUIRES_NEW`）、隔离级别（`READ_COMMITTED`/`REPEATABLE_READ`）。

#### 5.1.2 参数校验框架

**问题**：空字符串用户名、非法邮箱格式、超长密码可以打到数据库。

**方案**：
```java
// DTO 加注解
@Data
public class RegisterUserRequestDTO {
    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 50, message = "用户名长度2-50")
    private String username;

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 100, message = "密码长度6-100")
    private String password;
}

// Controller 加 @Valid
@PostMapping("/register")
public RegisterUserResponseDTO register(@Valid @RequestBody RegisterUserRequestDTO request) {
    // ...
}
```

**依赖**：`spring-boot-starter-validation`（包含 Hibernate Validator）。

**关键知识点**：`@Valid` 触发校验 → 校验失败抛 `MethodArgumentNotValidException` → 需要 `@ControllerAdvice` 统一处理。

#### 5.1.3 统一异常处理

**问题**：当前 gRPC 端的 `StatusRuntimeException` 会以 gRPC 错误码返回，但网关端收到的是 `StatusRuntimeException`（非 Spring 异常），需要转为 HTTP 友好格式。

**方案**：

```java
// api-gateway 全局异常处理
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(StatusRuntimeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleGrpcException(StatusRuntimeException e) {
        var status = e.getStatus();
        log.warn("gRPC error: code={}, description={}", status.getCode(), status.getDescription());
        
        var httpStatus = switch (status.getCode()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case ALREADY_EXISTS -> HttpStatus.CONFLICT;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case INVALID_ARGUMENT -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        
        return Map.of(
            "code", status.getCode().name(),
            "message", status.getDescription() != null ? status.getDescription() : "服务异常"
        );
    }
}
```

**关键知识点**：`@RestControllerAdvice` + `@ExceptionHandler` 是 Spring 全局异常处理标准方案。

#### 5.1.4 密码加密升级 BCrypt

**问题**：MD5 已不安全，彩虹表可秒破。

**方案**：
```java
// PasswordUtil 新增方法
public static String bcryptEncrypt(String rawPassword) {
    return BCryptPasswordEncoder().encode(rawPassword);
}

public static boolean bcryptMatch(String rawPassword, String encodedPassword) {
    return BCryptPasswordEncoder().matches(rawPassword, encodedPassword);
}

private static BCryptPasswordEncoder BCryptPasswordEncoder() {
    return new BCryptPasswordEncoder();
}
```

**依赖**：`spring-security-crypto`（不需要引入完整的 Spring Security，只依赖 crypto 模块）。

### 5.2 P1 强烈建议（可维护性）

#### 5.2.1 单元测试

```java
// Service 层单元测试（Mock Mapper）
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserService userService;

    @Test
    void register_success() {
        // given
        var user = new User();
        user.setEmail("test@mis.com");
        user.setPassword("123456");
        when(userMapper.selectByEmail("test@mis.com")).thenReturn(null);
        
        // when
        var result = userService.register(user);
        
        // then
        verify(userMapper).insert(any(User.class));
    }

    @Test
    void register_duplicateEmail_throwsAlreadyExists() {
        var user = new User();
        user.setEmail("exist@mis.com");
        when(userMapper.selectByEmail("exist@mis.com"))
            .thenReturn(new User());
        
        assertThrows(StatusRuntimeException.class, () -> userService.register(user));
    }
}
```

**关键知识点**：`@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks` + `when().thenReturn()` + `verify()`。

#### 5.2.2 集成测试（Testcontainers + gRPC）

```java
// gRPC 集成测试
@ExtendWith(MockitoExtension.class)
class UserGrpcControllerTest {

    // 使用 InProcessServerRule 在同一 JVM 内测试 gRPC
    @Rule
    public GrpcCleanupRule grpcCleanup = new GrpcCleanupRule();

    @Test
    void registerUser_success() throws Exception {
        // InProcessChannel → 直连 gRPC Controller，无需启动完整服务
        var channel = grpcCleanup.register(
            InProcessChannelBuilder.forName("test").directExecutor().build());
        var stub = UserServiceGrpc.newBlockingStub(channel);
        
        var response = stub.registerUser(
            RegisterUserParams.newBuilder()
                .setUsername("test")
                .setEmail("test@mis.com")
                .setPassword("123456")
                .build());
        
        assertThat(response.getUserId()).isGreaterThan(0);
    }
}
```

#### 5.2.3 接口文档（SpringDoc OpenAPI）

```yaml
# build.gradle 新增依赖
implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:2.5.0'
```

```java
// UserController 加注解
@Tag(name = "用户管理", description = "用户注册、登录、查询、删除接口")
@RestController
@RequestMapping("/api/v1/user")
public class UserController {

    @Operation(summary = "用户注册", description = "注册新用户，邮箱唯一")
    @PostMapping("/register")
    public RegisterUserResponseDTO register(@RequestBody RegisterUserRequestDTO request) {
        // ...
    }
}
```

启动后访问 `http://localhost:8888/swagger-ui.html` 即可看到交互式 API 文档。

#### 5.2.4 日志 MDC TraceId

```java
// gRPC 拦截器，从 Metadata 提取 trace-id 写入 MDC
public class TraceGrpcInterceptor implements ServerInterceptor {
    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call, Metadata headers,
            ServerCallHandler<ReqT, RespT> next) {
        String traceId = headers.get(Metadata.Key.of("x-trace-id", Metadata.ASCII_STRING_MARSHALLER));
        if (traceId == null) {
            traceId = UUID.randomUUID().toString().substring(0, 16);
        }
        MDC.put("traceId", traceId);
        return next.startCall(call, headers);
    }
}
```

日志格式：`[traceId:abc123def456] grpc register user, email:cooper@mis.com`

### 5.3 P2 架构演进（可扩展性）

#### 5.3.1 Envoy HTTP→gRPC 转码（接入公司生产架构）

```
当前架构（学习项目）：
  curl → api-gateway(REST+BlockingStub) → user-server(gRPC)

演进架构（公司生产）：
  curl → Istio Gateway → Envoy(HTTP→gRPC转码) → user-server(gRPC)
                              ↑
                        openapi.yaml（protoc生成）
```

**需要做的事**：
1. `user.proto` 添加 `google/api/annotations.proto` + `google/api/http.proto` 注解
2. protoc 编译时加 `grpc-gateway` / `protoc-gen-openapiv2` 插件生成 `openapi.yaml`
3. Istio 配置加载 `openapi.yaml`，Envoy 原生做 HTTP↔gRPC 转码
4. **删除 api-gateway 模块**

#### 5.3.2 多业务服务拆分

```
当前：api-gateway → user-server（1 个业务服务）

演进：
  api-gateway
    ├── todo-server  (gRPC, port 9091)
    ├── user-server  (gRPC, port 9090)
    ├── order-server (gRPC, port 9092)
    └── ...
```

**需要做的事**：
- 每个业务服务独立的 proto 定义
- api-gateway 的 `GrpcClientConfig` 为每个服务创建独立的 `ManagedChannel` + `BlockingStub`
- Proto 大仓按业务域分目录：`proto/todo/v1/`、`proto/user/v1/`、`proto/order/v1/`

#### 5.3.3 配置中心 + 服务发现

| 当前方案 | 生产方案 | 说明 |
|---------|---------|------|
| `application.yml` 多文件 | Apollo / Nacos Config | 配置热更新，无需重启 |
| 硬编码 IP:Port | K8s Service DNS / Consul | 服务动态发现，无需改配置 |
| `@Value` 注入 | `@ConfigurationProperties` | 类型安全的配置绑定 |

#### 5.3.4 链路追踪

```
请求链路：
  curl → api-gateway → user-server → MySQL

追踪可视化：
  ┌─ api-gateway ─── 5ms ──→ user-server ─── 12ms ──→ MySQL
  │     GET /user/1           getUserInfo           SELECT
  └──── 总耗时 17ms ──────────────────────────────────
```

**方案**：Micrometer Tracing + Zipkin/Jaeger

```yaml
# application.yml
management:
  tracing:
    sampling:
      probability: 1.0
  zipkin:
    tracing:
      endpoint: http://localhost:9411/api/v2/spans
```

### 5.4 P3 高级进阶（选学）

#### 5.4.1 gRPC 拦截器

| 拦截器类型 | 用途 | 场景 |
|-----------|------|------|
| `ServerInterceptor` | 服务端拦截 | 认证、限流、日志 MDC |
| `ClientInterceptor` | 客户端拦截 | 超时控制、重试、Metadata 注入 |
| `Metadata` | gRPC 请求头 | 传递 trace-id、token、租户信息 |

#### 5.4.2 gRPC 流式接口

```protobuf
// 服务端流式：客户端发1个请求，服务端持续推送多条响应
rpc StreamUserEvents (StreamUserEventsParams) returns (stream UserEventItem);

// 双向流式：客户端和服务端同时推送
rpc Chat (stream ChatMessage) returns (stream ChatMessage);
```

#### 5.4.3 gRPC 反射 + grpcurl 调试

```bash
# 启用 gRPC 反射后，可以直接用 grpcurl 调试（无需写客户端）
grpcurl -plaintext localhost:9090 list
grpcurl -plaintext localhost:9090 com.mis.api.user.v1.UserService/RegisterUser \
  -d '{"username":"test","email":"test@mis.com","password":"123456"}'
```

#### 5.4.4 Protobuf 向前向后兼容策略

| 操作 | 向后兼容（旧客户端↔新服务端） | 向前兼容（新客户端↔旧服务端） |
|------|--------------------------|--------------------------|
| 新增字段（新编号） | ✅ 旧客户端忽略新字段 | ✅ 新客户端发送新字段，旧服务端忽略 |
| 删除字段（保留编号） | ✅ 旧客户端不发送已删字段 | ✅ 新客户端不发送已删字段 |
| 修改字段类型 | ❌ 反序列化失败 | ❌ 反序列化失败 |
| 复用已删编号 | ❌ 语义混乱 | ❌ 语义混乱 |

**黄金规则**：永远只新增字段，永远不复用已删编号，永远不修改字段类型。

---

## 六、与公司生产环境的差距矩阵

### 6.1 功能维度对比表

| 维度 | 当前学习项目 | 公司生产环境 | 差距等级 | 优先级 |
|------|------------|-------------|---------|--------|
| **四层分层** | ✅ 完全实现 | ✅ 同样四层 | 无差距 | — |
| **模型隔离** | ✅ 三层模型完全隔离 | ✅ 同样三层 | 无差距 | — |
| **代码风格** | ✅ 注解组合/命名/日志完全对齐 | ✅ 同样规范 | 无差距 | — |
| **gRPC 服务端** | ✅ @GrpcService + StreamObserver | ✅ 相同 | 无差距 | — |
| **MapStruct Converter** | ✅ 5参数@Mapper配置 | ✅ 相同 | 无差距 | — |
| **Gradle 构建** | ✅ 多模块 + Spotless + SpotBugs | ✅ 相同 | 极小 | — |
| **事务管理** | ❌ 无 `@Transactional` | ✅ 全量使用 | 🔴 严重 | P0 |
| **参数校验** | ❌ 无 `@Valid` | ✅ `@Valid` + Hibernate Validator | 🔴 严重 | P0 |
| **密码加密** | ⚠️ MD5（不安全） | ✅ BCrypt | 🔴 严重 | P0 |
| **统一异常处理** | ❌ 无全局 Handler | ✅ gRPC ExceptionHandler + @ControllerAdvice | 🔴 严重 | P0 |
| **单元测试** | ❌ 无 | ✅ JUnit5 + Mockito，覆盖率 ≥ 80% | 🟡 明显 | P1 |
| **集成测试** | ❌ 无 | ✅ Testcontainers + 真实 DB | 🟡 明显 | P1 |
| **接口文档** | ❌ 无 | ✅ Swagger/OpenAPI | 🟡 明显 | P1 |
| **日志 TraceId** | ❌ 无 MDC | ✅ MDC + gRPC Metadata 传递 | 🟡 明显 | P1 |
| **数据库** | ⚠️ H2 内存库 | ✅ MySQL / PostgreSQL | 🟡 明显 | P1 |
| **HTTP→gRPC 转码** | ⚠️ api-gateway 模拟 | ✅ Istio Envoy 原生转码 | 🟢 进阶 | P2 |
| **服务发现** | ⚠️ 硬编码 IP:Port | ✅ K8s DNS / 配置中心 | 🟢 进阶 | P2 |
| **配置中心** | ⚠️ yml 文件 | ✅ Apollo / Nacos | 🟢 进阶 | P2 |
| **链路追踪** | ❌ 无 | ✅ Zipkin / Jaeger | 🟢 进阶 | P2 |
| **gRPC 拦截器** | ❌ 无 | ✅ 认证/限流/MDC | 🟢 进阶 | P3 |
| **gRPC 流式接口** | ❌ 无 Unary only | ✅ 含 Streaming 场景 | 🟢 进阶 | P3 |
| **CI/CD** | ❌ 无 | ✅ Jenkins / GitLab CI | 🟡 明显 | P1 |
| **容器编排** | ⚠️ docker-compose | ✅ Kubernetes | 🟢 进阶 | P2 |
| **API 版本化** | ⚠️ URL 路径 /api/v1/ | ✅ URL + Proto 包 v1/v2 | 🟢 进阶 | P2 |
| **优雅停机** | ❌ 无 | ✅ Spring Boot Graceful Shutdown | 🟡 明显 | P1 |

### 6.2 学习优先级建议

```
┌─────────────────────────────────────────────────────────────────┐
│                                                                 │
│  第一阶段：P0 补齐（1-2天）                                      │
│  ████████████████░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░  │
│  @Transactional + @Valid + BCrypt + GlobalExceptionHandler       │
│  目标：从"能跑"到"安全"                                          │
│                                                                 │
│  第二阶段：P1 强化（3-5天）                                       │
│  ░░░░░░░░░░░░░░░░████████████████████████████░░░░░░░░░░░░░░░░░  │
│  单元测试 + 集成测试 + Swagger + TraceId + MySQL迁移 + CI/CD      │
│  目标：从"学习项目"到"可维护项目"                                   │
│                                                                 │
│  第三阶段：P2 演进（1-2周）                                       │
│  ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░████████████░░░  │
│  Envoy转码 + 多服务拆分 + 配置中心 + 链路追踪 + K8s               │
│  目标：从"单服务"到"微服务"                                        │
│                                                                 │
│  第四阶段：P3 探索（按兴趣选学）                                    │
│  ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░██  │
│  gRPC拦截器 + Streaming + 反射调试 + Proto兼容策略               │
│  目标：深入 gRPC 生态                                             │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

---

## 附录

### A. 项目完整文件树

```
mis-learning-user-system/
├── build.gradle                          # 根构建配置（plugins + allprojects + subprojects）
├── settings.gradle                       # 子模块声明
├── deps.json                             # 公司 deps.json 思想还原
├── gradle/
│   └── wrapper/
│       └── gradle-wrapper.properties     # Gradle 8.7 包装器配置
├── Dockerfile.user-server                # user-server 多阶段构建
├── Dockerfile.api-gateway                # api-gateway 多阶段构建
├── docker-compose.yml                    # 双服务编排
├── README.md                             # 项目说明 + 启动指南
│
├── api-definitions/                      # Proto 协议大仓
│   ├── build.gradle                      # protobuf 插件编译配置
│   └── proto/
│       └── user.proto                    # 5个RPC + 10个Message
│
├── common-lib/                           # 通用工具库
│   ├── build.gradle
│   └── src/main/java/com/mis/common/
│       ├── converter/
│       │   └── BaseConverter.java        # MapStruct 基础接口
│       └── util/
│           └── PasswordUtil.java         # 密码加密工具
│
├── user-server/                          # gRPC 业务服务（核心模块）
│   ├── build.gradle
│   └── src/main/
│       ├── java/com/mis/svc/user/
│       │   ├── UserSvcApplication.java   # Spring Boot 启动类
│       │   ├── config/                   # 配置类（预留）
│       │   ├── controller/grpc/
│       │   │   └── UserGrpcController.java  # @GrpcService gRPC控制器
│       │   ├── entity/
│       │   │   └── User.java             # 数据库Entity
│       │   ├── mapper/
│       │   │   └── UserMapper.java       # MyBatis注解式Mapper
│       │   ├── mapstruct/
│       │   │   └── UserServerConverter.java  # PB↔Entity转换器
│       │   └── service/
│       │       └── UserService.java      # 业务逻辑Service
│       └── resources/
│           ├── application.yml           # 主配置
│           ├── application-dev.yml       # 开发环境
│           ├── application-test.yml      # 测试环境
│           ├── application-prod.yml      # 生产环境
│           └── schema.sql                # H2建表SQL
│
└── api-gateway/                          # REST HTTP网关
    ├── build.gradle
    └── src/main/
        ├── java/com/mis/gateway/
        │   ├── GatewayApplication.java   # Spring Boot 启动类
        │   ├── config/
        │   │   └── GrpcClientConfig.java # gRPC Stub配置
        │   ├── controller/
        │   │   └── UserController.java   # @RestController REST控制器
        │   ├── converter/
        │   │   └── UserGatewayConverter.java  # DTO↔PB转换器
        │   └── dto/
        │       ├── request/
        │       │   ├── RegisterUserRequestDTO.java
        │       │   └── LoginUserRequestDTO.java
        │       └── response/
        │           ├── RegisterUserResponseDTO.java
        │           ├── LoginUserResponseDTO.java
        │           ├── GetUserInfoResponseDTO.java
        │           ├── ListUsersResponseDTO.java
        │           └── DeleteUserResponseDTO.java
        └── resources/
            ├── application.yml
            ├── application-dev.yml
            ├── application-test.yml
            └── application-prod.yml
```

### B. curl 全链路测试命令速查

```bash
# ===== 基础配置 =====
BASE_URL=http://localhost:8888/api/v1/user

# 1. 用户注册
curl -X POST $BASE_URL/register \
  -H "Content-Type: application/json" \
  -d '{"username":"cooper","email":"cooper@mis.com","password":"123456"}'
# 预期: {"userId":1}

# 2. 用户登录
curl -X POST $BASE_URL/login \
  -H "Content-Type: application/json" \
  -d '{"email":"cooper@mis.com","password":"123456"}'
# 预期: {"userId":1,"username":"cooper"}

# 3. 查询用户详情
curl $BASE_URL/1
# 预期: {"userId":1,"username":"cooper","email":"cooper@mis.com"}

# 4. 分页查询用户列表
curl "$BASE_URL/list?pageNum=1&pageSize=10"
# 预期: {"users":[...],"pagination":{"total":1,"pageNum":1,"pageSize":10}}

# 5. 删除用户
curl -X DELETE $BASE_URL/1
# 预期: {"success":true}

# 6. 验证删除（应返回错误）
curl $BASE_URL/1
# 预期: gRPC NOT_FOUND 错误

# 7. 重复注册（应返回错误）
curl -X POST $BASE_URL/register \
  -H "Content-Type: application/json" \
  -d '{"username":"cooper","email":"cooper@mis.com","password":"123456"}'
# 预期: gRPC ALREADY_EXISTS 错误
```

### C. 常见编译/运行问题排查

| 问题 | 原因 | 解决方案 |
|------|------|---------|
| `./gradlew: command not found` | 无 Gradle Wrapper | 运行 `gradle wrapper` 生成，或安装 Gradle |
| `Cannot resolve com.mis.api.user.v1` | Proto 未编译 | 先执行 `./gradlew :api-definitions:generateProto` |
| `Connection refused: 127.0.0.1:9090` | user-server 未启动 | 先启动 user-server，再启动 api-gateway |
| `H2 Console 404` | H2 控制台未启用 | `application-dev.yml` 添加 `spring.h2.console.enabled=true` |
| MapStruct 未生成 Impl | 注解处理器未配置 | `build.gradle` 确认 `annotationProcessor` 包含 mapstruct |
| `PB field not set` | Builder 漏调 `build()` | 检查是否所有 `newBuilder()` 链都以 `.build()` 结尾 |
| Spotless 格式化失败 | 代码不符合 Google Java Format | 执行 `./gradlew spotlessApply` 自动修复 |
| Docker 容器间无法通信 | 网络配置错误 | 确认 `docker-compose.yml` 中两个服务在同一 `networks` 下 |
| `DELETE` 请求 403 | curl 默认不发送 body | 使用 `curl -X DELETE` 显式指定方法 |

---

> **最后的话**：这个项目的真正价值不在于代码本身，而在于你通过它建立了一个**心智模型**——当你打开公司任何 Java 服务代码时，每个类、每个注解、每层调用链都能瞬间理解其位置和作用。这就是"体系化学习"和"零散问答"的区别。
