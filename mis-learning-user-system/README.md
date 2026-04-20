# mis-learning-user-system

> 学习专用 · 企业级 SpringBoot gRPC 微服务框架 · 公司原生风格完全复刻版
>
> 对标公司生产架构 1:1 复刻，覆盖整套框架底层原理、链路流转、开发模式。

---

## 整体架构

```
外部 curl/Postman
      │
      │ RESTful HTTP  (JSON)
      ▼
┌─────────────────────────────────────┐
│  api-gateway  (Spring Boot Web)     │
│  Port: 8888                         │
│  @RestController                    │
│  UserController                     │
│  UserGatewayConverter (MapStruct)   │
│  GrpcClientConfig (BlockingStub)    │
└──────────────┬──────────────────────┘
               │
               │ gRPC RPC  (Protobuf二进制)
               │ 硬编码 IP:Port 服务发现
               │ (dev: 127.0.0.1:9090)
               ▼
┌─────────────────────────────────────┐
│  user-server  (Spring Boot gRPC)    │
│  gRPC Port: 9090                    │
│  @GrpcService                       │
│  UserGrpcController                 │
│  UserService  (业务逻辑)            │
│  UserServerConverter (MapStruct)    │
│  UserMapper  (MyBatis)              │
│  H2 内存数据库                       │
└─────────────────────────────────────┘
```

---

## 模块目录

```
mis-learning-user-system/
├── api-definitions/          # Proto协议定义模块（公司api-definitions同款）
│   ├── proto/
│   │   └── user.proto        # 用户模块完整Proto定义（5个RPC接口）
│   └── build.gradle          # protoc编译配置，生成Java PB代码
│
├── common-lib/                # 公共工具库（公司common-lib同款）
│   └── src/main/java/com/mis/common/
│       ├── converter/BaseConverter.java   # Converter标记接口
│       └── util/PasswordUtil.java        # 密码加密工具
│
├── user-server/               # 内部gRPC业务服务（完全复刻TodoServer目录规范）
│   └── src/main/java/com/mis/svc/user/
│       ├── UserSvcApplication.java        # SpringBoot启动类
│       ├── config/                        # 配置类
│       ├── controller/grpc/
│       │   └── UserGrpcController.java   # @GrpcService gRPC控制器（核心）
│       ├── entity/
│       │   └── User.java                 # 数据库Entity
│       ├── mapper/
│       │   └── UserMapper.java           # MyBatis持久层Mapper
│       ├── mapstruct/
│       │   └── UserServerConverter.java  # PB ↔ Entity 转换器（MapStruct）
│       ├── service/
│       │   └── UserService.java          # 业务逻辑层
│       └── resources/
│           ├── application.yml           # 主配置
│           ├── application-dev.yml       # 开发环境（默认）
│           ├── application-test.yml      # 测试环境
│           ├── application-prod.yml      # 生产环境
│           └── schema.sql               # H2表结构初始化
│
├── api-gateway/               # 对外REST网关模块（模拟公司Envoy HTTP↔gRPC转发层）
│   └── src/main/java/com/mis/gateway/
│       ├── GatewayApplication.java       # SpringBoot启动类
│       ├── config/
│       │   └── GrpcClientConfig.java     # gRPC BlockingStub注入配置
│       ├── controller/
│       │   └── UserController.java       # @RestController REST入口
│       ├── converter/
│       │   └── UserGatewayConverter.java # REST DTO ↔ PB 转换器（MapStruct）
│       └── dto/
│           ├── request/                  # 对外请求DTO
│           └── response/                 # 对外响应DTO
│
├── deps.json                  # 公司同款多模块本地依赖声明文件
├── build.gradle               # 根Gradle多模块构建配置
├── settings.gradle            # 多模块声明
├── Dockerfile.user-server     # user-server镜像构建文件
├── Dockerfile.api-gateway     # api-gateway镜像构建文件
├── docker-compose.yml         # 多服务容器编排
└── README.md
```

---

## 本地开发启动

### 前置条件
- JDK 17
- Gradle 8.7（或使用项目内置 `./gradlew`）

### Step 1：编译 Proto 生成 PB 代码

```bash
cd mis-learning-user-system
./gradlew :api-definitions:generateProto
```

生成代码路径：`api-definitions/build/generated/source/proto/main/`

### Step 2：启动 user-server（先启动）

```bash
./gradlew :user-server:bootRun
```

默认端口：
- HTTP: `8080`（H2 Console: http://localhost:8080/h2-console）
- gRPC: `9090`

### Step 3：启动 api-gateway

```bash
./gradlew :api-gateway:bootRun
```

默认端口：
- HTTP: `8888`（REST接口入口）

---

## API 接口测试（curl示例）

### 用户注册
```bash
curl -X POST http://localhost:8888/api/v1/user/register \
  -H "Content-Type: application/json" \
  -d '{"username":"cooper","email":"cooper@mis.com","password":"123456"}'

# 响应：{"userId":1}
```

### 用户登录
```bash
curl -X POST http://localhost:8888/api/v1/user/login \
  -H "Content-Type: application/json" \
  -d '{"email":"cooper@mis.com","password":"123456"}'

# 响应：{"userId":1,"username":"cooper"}
```

### 查询用户详情
```bash
curl http://localhost:8888/api/v1/user/1

# 响应：{"userId":1,"username":"cooper","email":"cooper@mis.com"}
```

### 用户列表（分页）
```bash
curl "http://localhost:8888/api/v1/user/list?pageNum=1&pageSize=10"

# 响应：{"users":[...],"pagination":{"total":1,"pageNum":1,"pageSize":10}}
```

### 删除用户
```bash
curl -X DELETE http://localhost:8888/api/v1/user/1

# 响应：{"success":true}
```

---

## Docker 部署

```bash
# 构建并启动全部服务
docker-compose up --build

# 后台运行
docker-compose up --build -d

# 停止
docker-compose down
```

---

## 公司标准新增接口完整开发 8 步流程

> 完全对标公司原生开发流程，以后在公司新增接口完全按此执行：

1. **Proto定义**：在 `api-definitions/proto/user.proto` 添加新 rpc 方法 + 请求/响应 message
2. **编译生成PB**：`./gradlew :api-definitions:generateProto` 生成新方法的Java PB类
3. **网关DTO**：在 `api-gateway/dto/` 新增请求/响应DTO类
4. **网关Controller**：在 `UserController.java` 新增 `@GetMapping/@PostMapping` 方法
5. **网关Converter**：在 `UserGatewayConverter.java` 新增 DTO↔PB 转换方法
6. **gRPC Controller**：在 `UserGrpcController.java` `@Override` 新增 gRPC 方法实现
7. **Service业务逻辑**：在 `UserService.java` 实现业务逻辑
8. **Mapper持久层**：在 `UserMapper.java` 新增SQL查询方法（如需要）

---

## 核心原理对照表

| 本学习项目 | 公司生产对应 |
|-----------|-------------|
| `api-definitions` | `mis-api-definitions` Proto大仓 |
| `api-gateway` (Spring MVC) | `mis-admin-api` + Istio Envoy HTTP↔gRPC转码 |
| `user-server` | TodoServer / AccountServer 业务服务 |
| `UserGatewayConverter` | `AccountConverter` / `TodoConverter`（网关层） |
| `UserServerConverter` | `AccountConverter` / `TodoConverter`（服务层） |
| `UserGrpcController` | `AccountController` / `TodoController` |
| `deps.json` | 公司原生 `deps.json` 多模块依赖声明 |
| H2内存数据库 | MySQL / PostgreSQL（生产数据库） |
| 硬编码IP:Port服务发现 | K8s Service DNS / 配置中心 |

---

## gRPC 全链路流转（以删除接口为例）

```
1. curl DELETE /api/v1/user/1 → Tomcat接收HTTP请求
2. SpringMVC路由匹配 → UserController.deleteUser(@PathVariable userId=1)
3. DeleteUserParams.newBuilder().setUserId(1).build() 构建不可变PB请求对象
4. userServiceBlockingStub.deleteUser(pbRequest) 发起gRPC调用
5. gRPC框架序列化PB → 二进制流 → 通过TCP发送到 user-server:9090
6. user-server gRPC框架反序列化二进制 → DeleteUserParams PB对象（Params自动填充）
7. gRPC路由匹配 → UserGrpcController.deleteUser()（Base类注册路由）
8. userService.deleteById(userId) 执行逻辑删除
9. UserMapper.logicDeleteById() 执行SQL: UPDATE t_user SET deleted=1
10. DeleteUserResult.newBuilder().setSuccess(true).build() 构建PB响应
11. responseObserver.onNext(result) + onCompleted() 返回gRPC响应
12. 网关BlockingStub接收PB响应
13. userGatewayConverter.toDeleteUserResponse(pbResponse) 转为DTO
14. Jackson序列化DTO为JSON: {"success":true} 返回HTTP响应
```
