# Spring Boot 用户注册登录系统（实战重构·续）

# 第三部分：Spring Boot 用户注册登录系统（实战重构）

本部分基于前面的理论和对比，实战重构原生Spring用户注册登录系统，升级为Spring Boot版本。全程贴合Go程序员\+架构师视角，保留原有核心业务逻辑（注册、登录、AOP日志），重点展示Spring Boot的优化点，所有代码可直接复制使用，步骤清晰、可复现，确保大家能亲手完成项目重构，掌握Spring Boot的实战用法。

重构目标：

- 干掉所有XML配置，使用application\.yml统一配置；

- 使用Spring Boot starter依赖，简化依赖管理；

- 编写Spring Boot启动类，实现一键启动；

- 优化Controller，使用@RestController实现RESTful API；

- 保留原有Service、Mapper、AOP逻辑，适配Spring Boot自动装配；

- 实现编译、测试、启动全流程，确保功能正常。

## 3\.1 开发环境准备（Mac适配）

确保本地环境符合要求，避免后续开发、部署出现问题，适配Mac系统：

- JDK：1\.8\+（推荐1\.8，兼容所有Spring Boot版本），终端输入`java \-version`验证，出现类似如下信息即为正常：
       `java version \&\#34;1\.8\.0\_391\&\#34;
Java\(TM\) SE Runtime Environment \(build 1\.8\.0\_391\-b13\)
Java HotSpot\(TM\) 64\-Bit Server VM \(build 25\.391\-b13, mixed mode\)`

- Gradle：7\.0\+（无需手动安装，项目自带gradlew脚本），终端输入`\./gradlew \-v`验证，Spring Boot插件会自动适配Gradle版本，无需额外配置；

- IDE：IntelliJ IDEA（推荐），支持Spring Boot开发，自动识别启动类、依赖，可直接创建Spring Boot项目，简化搭建流程；

- 辅助工具：Postman（用于接口测试，类比Go开发中的Postman/ApiPost，验证接口正确性）、H2控制台（用于查看数据库数据，调试便捷）。

环境验证小贴士（Mac专属）：若终端输入`java \-version`提示“command not found”，需配置JDK环境变量，步骤如下（简化版，无需复杂操作）：
      `\# 1\. 查看JDK安装路径（默认路径）
/usr/libexec/java\_home \-V
\# 2\. 打开bash配置文件（若用zsh则打开\~/\.zshrc）
open \~/\.bash\_profile
\# 3\. 添加环境变量（替换路径为上一步查询到的JDK路径）
export JAVA\_HOME=/Library/Java/JavaVirtualMachines/jdk1\.8\.0\_391\.jdk/Contents/Home
export PATH=$JAVA\_HOME/bin:$PATH
\# 4\. 生效配置
source \~/\.bash\_profile
\# 5\. 再次验证
java \-version`

## 3\.2 项目初始化（Spring Boot项目搭建·Mac适配）

Spring Boot项目搭建有两种方式：IDE创建（推荐，便捷高效）、官网生成（适配所有系统），这里重点讲解Mac环境下IDE创建方式，类比Go项目使用IDE创建main\.go的流程，步骤清晰可复现。

### 3\.2\.1 IDE创建Spring Boot项目（IntelliJ IDEA）

1. 打开IntelliJ IDEA，点击「New Project」，选择「Spring Initializr」（Spring Boot项目初始化工具，类似Go的gin\-cli脚手架）；

2. 配置项目基础信息（类比Go项目设置module名称、版本）：
        

    - Name：spring\-boot\-user\-register（项目名称，可自定义）；

    - Location：选择Mac本地目录（如\~/Documents/Code/SpringBoot）；

    - Language：Java（核心开发语言）；

    - Spring Boot Version：3\.1\.4（稳定版，与前面依赖版本一致，避免版本冲突）；

    - Group：com\.demo（包名，遵循Java规范，类比Go的module名称）；

    - Artifact：user\-register（项目标识）；

    - Package name：com\.demo（默认与Group一致，无需修改）；

    - Java Version：8（与本地JDK版本一致）。

3. 选择依赖（核心步骤，类比Go项目引入gin、gorm依赖）：
        说明：选择依赖后，IDEA会自动生成build\.gradle\.kts文件，自动引入starter依赖，无需手动编写依赖配置，体现Spring Boot“开箱即用”优势。

    - Web → Spring Web（对应spring\-boot\-starter\-web，Web开发核心依赖）；

    - SQL → MyBatis Framework（对应mybatis\-spring\-boot\-starter，MyBatis整合依赖）；

    - SQL → H2 Database（H2内存数据库，便于调试，无需安装本地数据库）；

    - Developer Tools → Spring Boot DevTools（可选，热部署工具，修改代码无需重启服务，提升开发效率）。

4. 点击「Create」，等待项目初始化完成，初始化成功后，IDEA会自动生成Spring Boot项目的默认目录结构（与前面对比的Spring Boot目录一致）。

### 3\.2\.2 项目目录完善（贴合业务需求）

初始化后的项目目录已遵循Spring Boot约定，我们只需补充业务所需的包和文件，类比Go项目补充model、handler、dao目录，步骤如下：

```plain text
spring-boot-user-register/
├── build.gradle.kts          # Gradle核心配置文件（自动生成，已包含所需依赖）
├── settings.gradle.kts       # Gradle项目设置
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/
│   │   │       └── demo/
│   │   │           ├── UserRegisterApplication.java # 启动类（自动生成）
│   │   │           ├── model/         # 新增：实体类目录（对应数据库表）
│   │   │           ├── mapper/        # 新增：持久层目录（MyBatis Mapper接口）
│   │   │           ├── service/       # 新增：业务层目录（核心业务逻辑）
│   │   │           │   └── impl/      # 新增：业务层实现类目录
│   │   │           ├── controller/    # 新增：接口层目录（RESTful API）
│   │   │           ├── aspect/        # 新增：AOP切面目录（日志、异常处理）
│   │   │           └── exception/     # 新增：异常处理目录（自定义异常）
│   │   └── resources/
│   │       ├── application.yml        # 统一配置文件（核心，需修改）
│   │       └── mybatis/               # 新增：MyBatis XML映射文件目录（可选）
│   └── test/                         # 测试代码目录（自动生成，可补充测试用例）
└── README.md
```

说明：目录结构完全遵循Spring Boot约定，无需手动配置组件扫描路径，Spring Boot会自动扫描com\.demo包及其子包下的所有组件（Controller、Service、Mapper等），类比Go项目遵循src目录约定，无需手动配置包扫描。

### 3\.2\.3 核心配置完善（application\.yml）

初始化后的application\.yml文件为空，我们需要补充业务所需的配置（服务器、数据库、MyBatis、日志），直接复制以下配置即可，所有配置已适配实战需求，类比Go项目编写config\.yaml：

```yaml
# 服务器配置（内嵌Tomcat，适配Mac本地启动）
server:
  port: 8080 # 端口号，默认8080，可修改（如8081，避免端口冲突）
  servlet:
    context-path: / # 应用上下文路径，默认/，接口前缀为http://localhost:8080/
  tomcat:
    uri-encoding: UTF-8 # 编码格式，避免中文乱码（Mac下常见坑点）
    max-threads: 100 # 最大线程数，控制并发能力，适配本地调试
    min-spare-threads: 10 # 最小空闲线程数

# 数据库配置（H2内存数据库，无需安装，重启服务后数据会清空，适合调试）
spring:
  datasource:
    url: jdbc:h2:mem:testdb # H2内存数据库URL，mem表示内存模式，testdb为数据库名
    driver-class-name: org.h2.Driver # H2驱动类（自动引入，无需手动下载）
    username: sa # 默认用户名
    password: # 默认密码为空，可自定义（如123456）
  # H2控制台配置（便于调试，查看数据库数据）
  h2:
    console:
      enabled: true # 开启H2控制台
      path: /h2-console # 控制台访问路径：http://localhost:8080/h2-console
      settings:
        web-allow-others: true # 允许外部访问（Mac下本地调试可开启）

# MyBatis配置（适配自动装配，无需手动配置SqlSessionFactory）
mybatis:
  configuration:
    map-underscore-to-camel-case: true # 开启驼峰命名映射（数据库user_name → 实体类userName）
    log-impl: org.apache.ibatis.logging.stdout.StdOutImpl # 可选，控制台打印SQL语句，便于调试
  mapper-locations: classpath:mybatis/*.xml # MyBatis XML映射文件路径（若用注解写SQL可省略）
  type-aliases-package: com.demo.model # 实体类包路径，简化别名（如User可直接使用，无需写全类名）

# 日志配置（简化版，默认集成Logback，类比Go的zap日志框架）
logging:
  level:
    root: info # 根日志级别
    com.demo.mapper: debug # Mapper接口日志级别，便于查看SQL执行语句
    com.demo.service: info # 业务层日志级别
    com.demo.controller: info # 接口层日志级别

# 热部署配置（可选，DevTools依赖生效）
spring:
  devtools:
    restart:
      enabled: true # 开启热部署
      additional-paths: src/main/java # 监听Java代码修改
      exclude: WEB-INF/** # 排除无需监听的目录
```

配置说明（Mac适配重点）：

- Tomcat编码配置：Mac下默认编码可能为UTF\-8，但手动配置可避免中文乱码坑点；

- H2控制台配置：开启web\-allow\-others，可在Mac浏览器中直接访问，无需额外配置权限；

- 热部署配置：Mac下开发时，修改代码后无需重启服务，IDEA会自动重启，提升开发效率（需开启IDEA的自动编译功能）。

## 3\.3 核心代码实现（全实战代码，可直接复制）

本部分实现核心业务逻辑：用户注册（校验用户名唯一性、密码加密）、用户登录（账号密码校验、返回登录状态）、AOP日志切面（记录接口请求、响应信息），所有代码贴合企业级开发规范，同时适配Spring Boot自动装配，类比Go项目编写model、dao、service、handler层代码。

核心原则：保留原生Spring的业务逻辑，简化配置相关代码，突出Spring Boot“自动装配”“简化开发”的优势，所有代码可直接复制到对应目录，无需修改。

### 3\.3\.1 实体类（model层）：User\.java

对应数据库user表，类比Go的struct结构体，用于封装用户信息，放在com\.demo\.model包下：

```java
package com.demo.model;

import lombok.Data;

/**
 * 用户实体类（对应数据库user表）
 * 类比Go的struct，lombok的@Data注解自动生成getter、setter、toString方法，简化代码（类似Go的struct标签）
 */
@Data
public class User {
    // 用户ID（自增）
    private Integer id;
    // 用户名（唯一）
    private String username;
    // 密码（加密存储，不存储明文）
    private String password;
    // 手机号（可选，扩展字段）
    private String phone;
    // 创建时间（可选，扩展字段）
    private String createTime;
}

```

依赖说明：lombok依赖需手动添加到build\.gradle\.kts中（简化实体类代码，类比Go的第三方工具包），添加位置在dependencies块中：

```kotlin
// lombok依赖（简化实体类，自动生成getter/setter）
implementation("org.projectlombok:lombok:1.18.28")
annotationProcessor("org.projectlombok:lombok:1.18.28")
```

说明：添加后，IDEA需安装lombok插件（Preferences → Plugins → 搜索Lombok → 安装重启），否则会提示注解报错，类比Go项目安装第三方依赖后需要导入包。

### 3\.3\.2 持久层（mapper层）：UserMapper\.java

MyBatis Mapper接口，用于操作数据库，类比Go的dao层接口，放在com\.demo\.mapper包下，Spring Boot会自动扫描该接口，生成代理对象，无需手动配置：

```java
package com.demo.mapper;

import com.demo.model.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 用户持久层接口（MyBatis Mapper）
 * @Mapper注解：标记该接口为MyBatis Mapper接口，Spring Boot自动扫描并生成代理对象
 * 类比Go的dao层接口，定义数据库操作方法
 */
@Mapper
public interface UserMapper {

    /**
     * 根据用户名查询用户（注册校验、登录校验）
     * @param username 用户名
     * @return 用户信息（无则返回null）
     */
    @Select("select id, username, password, phone, createTime from user where username = #{username}")
    User selectByUsername(String username);

    /**
     * 用户注册（插入用户信息）
     * @param user 用户实体类
     * @return 影响行数（1表示成功，0表示失败）
     */
    @Insert("insert into user(username, password, phone, createTime) values(#{username}, #{password}, #{phone}, #{createTime})")
    int insert(User user);
}

```

说明：

- @Mapper注解：替代原生Spring中手动配置MapperScannerConfigurer，Spring Boot自动扫描该注解标记的接口，生成代理对象，类比Go的gorm中定义Repository接口；

- 使用注解编写SQL：简化MyBatis XML配置，若SQL复杂，可编写XML映射文件（放在resources/mybatis目录下），与application\.yml中mapper\-locations配置对应；

- 无需手动注册Mapper接口，Spring Boot自动装配，省去原生Spring的XML配置步骤。

### 3\.3\.3 业务层（service层）：UserService\.java \+ UserServiceImpl\.java

业务层负责核心业务逻辑处理（注册校验、密码加密、登录校验），类比Go的service层，分为接口和实现类，放在com\.demo\.service和com\.demo\.service\.impl包下。

#### 3\.3\.3\.1 业务层接口：UserService\.java

```java
package com.demo.service;

import com.demo.model.User;

/**
 * 用户业务层接口
 * 类比Go的service层接口，定义业务方法
 */
public interface UserService {

    /**
     * 用户注册
     * @param user 用户实体类（包含用户名、密码、手机号）
     * @return 注册结果（true：成功，false：失败）
     */
    boolean register(User user);

    /**
     * 用户登录
     * @param username 用户名
     * @param password 明文密码（需与数据库加密密码对比）
     * @return 登录结果（true：成功，false：失败）
     */
    boolean login(String username, String password);
}

```

#### 3\.3\.3\.2 业务层实现类：UserServiceImpl\.java

```java
package com.demo.service.impl;

import com.demo.mapper.UserMapper;
import com.demo.model.User;
import com.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 用户业务层实现类
 * @Service注解：标记该类为Spring Bean，Spring Boot自动扫描并注册到IoC容器
 * 类比Go的service层实现，注入dao层依赖，处理业务逻辑
 */
@Service
public class UserServiceImpl implements UserService {

    // 自动注入UserMapper代理对象（Spring Boot自动装配，无需手动配置）
    @Autowired
    private UserMapper userMapper;

    /**
     * 用户注册逻辑：
     * 1. 校验用户名是否已存在（查询数据库）；
     * 2. 密码加密（MD5加密，简化处理，企业级可使用BCrypt）；
     * 3. 补充创建时间，插入数据库；
     * 4. 返回注册结果。
     */
    @Override
    public boolean register(User user) {
        // 1. 校验用户名唯一性
        User existUser = userMapper.selectByUsername(user.getUsername());
        if (existUser != null) {
            // 用户名已存在，注册失败
            return false;
        }
        // 2. 密码加密（MD5加密，Spring自带工具类，类比Go的crypto/md5包）
        String encryptedPassword = DigestUtils.md5DigestAsHex(user.getPassword().getBytes());
        user.setPassword(encryptedPassword);
        // 3. 补充创建时间（当前时间，格式：yyyy-MM-dd HH:mm:ss）
        String createTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        user.setCreateTime(createTime);
        // 4. 插入数据库，返回影响行数
        int rows = userMapper.insert(user);
        return rows > 0;
    }

    /**
     * 用户登录逻辑：
     * 1. 根据用户名查询用户；
     * 2. 校验用户是否存在；
     * 3. 密码对比（明文密码加密后与数据库密码对比）；
     * 4. 返回登录结果。
     */
    @Override
    public boolean login(String username, String password) {
        // 1. 根据用户名查询用户
        User user = userMapper.selectByUsername(username);
        // 2. 校验用户是否存在
        if (user == null) {
            return false;
        }
        // 3. 密码对比（明文密码加密后与数据库密码对比）
        String encryptedPassword = DigestUtils.md5DigestAsHex(password.getBytes());
        return encryptedPassword.equals(user.getPassword());
    }
}

```

核心亮点（Spring Boot优化点）：

- @Service注解：标记该类为Spring Bean，Spring Boot自动扫描并注册到IoC容器，无需手动在XML中配置Bean；

- @Autowired注解：自动注入UserMapper代理对象，Spring Boot自动完成依赖注入，无需手动创建UserMapper实例，类比Go的wire工具自动注入依赖；

- 密码加密：使用Spring自带的DigestUtils工具类，无需手动引入第三方加密依赖，体现“开箱即用”优势。

### 3\.3\.4 接口层（controller层）：UserController\.java

接口层负责接收前端请求、返回响应结果，实现RESTful API，类比Go的handler层，放在com\.demo\.controller包下，使用@RestController注解（Spring Boot专属，简化配置）。

```java
package com.demo.controller;

import com.demo.model.User;
import com.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户接口层（RESTful API）
 * @RestController注解：等价于@Controller + @ResponseBody，自动将返回值转为JSON格式
 * 类比Go的handler层，处理HTTP请求，调用service层方法
 */
@RestController
@RequestMapping("/user") // 接口前缀，所有接口路径都以/user开头（如/user/register）
public class UserController {

    // 自动注入UserService Bean（Spring Boot自动装配）
    @Autowired
    private UserService userService;

    /**
     * 用户注册接口（POST请求）
     * @RequestBody：接收前端传递的JSON格式参数，自动转为User实体类（类比Go的json.Unmarshal）
     * @return 响应结果（JSON格式，包含code：状态码，msg：提示信息）
     */
    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody User user) {
        Map<String, Object&gt; response = new HashMap<>();
        try {
            // 调用业务层注册方法
            boolean result = userService.register(user);
            if (result) {
                response.put("code", 200);
                response.put("msg", "注册成功");
            } else {
                response.put("code", 400);
                response.put("msg", "用户名已存在，注册失败");
            }
        } catch (Exception e) {
            response.put("code", 500);
            response.put("msg", "注册异常，请稍后重试");
            e.printStackTrace();
        }
        return response;
    }

    /**
     * 用户登录接口（POST请求）
     * @RequestBody：接收前端传递的JSON格式参数（username、password）
     * @return 响应结果（JSON格式）
     */
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, String> params) {
        Map<String, Object> response = new HashMap<>();
        try {
            // 获取前端传递的用户名和密码
            String username = params.get("username");
            String password = params.get("password");
            // 校验参数（简化处理，企业级可使用JSR380校验）
            if (username == null || password == null || username.isEmpty() || password.isEmpty()) {
                response.put("code", 400);
                response.put("msg", "用户名或密码不能为空");
                return response;
            }
            // 调用业务层登录方法
            boolean result = userService.login(username, password);
            if (result) {
                response.put("code", 200);
                response.put("msg", "登录成功");
            } else {
                response.put("code", 400);
                response.put("msg", "用户名或密码错误，登录失败");
            }
        } catch (Exception e) {
            response.put("code", 500);
            response.put("msg", "登录异常，请稍后重试");
            e.printStackTrace();
        }
        return response;
    }
}

```

核心亮点（Spring Boot优化点）：

- @RestController注解：替代原生Spring的@Controller \+ @ResponseBody，自动将返回值转为JSON格式，无需手动配置消息转换器，类比Go的gin框架自动返回JSON；

- @RequestBody注解：自动将前端传递的JSON参数转为Java实体类/Map，无需手动解析JSON（类似Go的json\.Unmarshal），简化参数接收流程；

- 无需手动配置DispatcherServlet、HandlerMapping等，Spring Boot自动装配Web相关组件，接口编写完成后即可直接访问。

### 3\.3\.5 AOP切面（aspect层）：LogAspect\.java

AOP切面用于记录接口请求、响应信息（日志打印），类比Go的中间件（如gin的日志中间件），放在com\.demo\.aspect包下，Spring Boot自动开启AOP自动代理，无需手动配置。

```java
package com.demo.aspect;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * AOP日志切面（记录接口请求、响应日志）
 * @Aspect注解：标记该类为AOP切面类
 * @Component注解：标记该类为Spring Bean，Spring Boot自动扫描注册
 * 类比Go的gin日志中间件，在接口请求前后打印日志
 */
@Aspect
@Component
public class LogAspect {

    // 切入点：拦截com.demo.controller包下的所有方法（所有接口）
    @Pointcut("execution(* com.demo.controller.*.*(..))")
    public void logPointcut() {}

    /**
     * 前置通知：接口请求前打印日志（请求时间、请求地址、请求方法）
     * @param joinPoint 切入点信息（包含接口方法、参数等）
     */
    @Before("logPointcut()")
    public void beforeLog(JoinPoint joinPoint) {
        // 获取请求信息
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        HttpServletRequest request = attributes.getRequest();
        // 打印日志（时间、请求地址、请求方法、接口路径）
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String url = request.getRequestURL().toString();
        String method = request.getMethod();
        String className = joinPoint.getTarget().getClass().getName();
        String methodName = joinPoint.getSignature().getName();
        System.out.printf("[%s] 接口请求：URL=%s, 方法=%s, 接口类=%s, 接口方法=%s%n",
                time, url, method, className, methodName);
    }

    /**
     * 后置通知：接口响应后打印日志（响应时间、响应结果）
     * @param result 接口返回的响应结果
     */
    @AfterReturning(pointcut = "logPointcut()", returning = "result")
    public void afterReturningLog(Object result) {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        System.out.printf("[%s] 接口响应：响应结果=%s%n", time, result.toString());
    }
}

```

核心亮点（Spring Boot优化点）：

- @Aspect \+ @Component注解：替代原生Spring中手动配置AOP自动代理（aop:aspectj\-autoproxy），Spring Boot自动识别切面类，开启AOP功能；

- 无需手动配置切入点、通知类型，通过注解即可完成AOP切面编写，类比Go的中间件编写，简洁高效；

- 通过RequestContextHolder获取请求信息，无需手动注入HttpServletRequest，简化代码。

### 3\.3\.6 自定义异常（exception层，可选）

为了让异常处理更规范，新增自定义异常类，类比Go的自定义error，放在com\.demo\.exception包下，可根据业务需求扩展：

```java
package com.demo.exception;

/**
 * 自定义异常类（业务异常）
 * 类比Go的自定义error，用于处理业务中的异常场景（如用户名已存在、参数错误）
 */
public class BusinessException extends RuntimeException {
    // 异常状态码
    private Integer code;

    // 构造方法
    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    // getter方法
    public Integer getCode() {
        return code;
    }
}

```

异常处理优化（可选）：可新增全局异常处理器，统一处理接口异常，返回规范的响应结果，避免接口抛出异常时返回杂乱信息，代码如下（放在com\.demo\.exception包下）：

```java
package com.demo.exception;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * 全局异常处理器（Spring Boot专属）
 * @RestControllerAdvice：全局异常处理注解，拦截所有@RestController的接口异常
 * 类比Go的中间件统一处理error，返回规范响应
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 处理自定义业务异常
    @ExceptionHandler(BusinessException.class)
    public Map<String, Object> handleBusinessException(BusinessException e) {
        Map&lt;String, Object&gt; response = new HashMap<>();
        response.put("code", e.getCode());
        response.put("msg", e.getMessage());
        return response;
    }

    // 处理全局异常（所有未捕获的异常）
    @ExceptionHandler(Exception.class)
    public Map<String, Object> handleGlobalException(Exception e) {
        Map&lt;String, Object&gt; response = new HashMap<>();
        response.put("code", 500);
        response.put("msg", "服务器异常，请稍后重试");
        e.printStackTrace();
        return response;
    }
}

```

说明：全局异常处理器无需手动配置，Spring Boot自动扫描生效，类比Go的中间件自动生效，简化异常处理流程。

## 3\.4 数据库初始化（H2内存数据库）

H2内存数据库无需安装，启动服务后自动创建数据库，但需要手动初始化user表（否则接口调用会报错），有两种方式初始化表结构，选择一种即可，类比Go项目初始化数据库表。

### 3\.4\.1 方式1：使用SQL脚本初始化（推荐）

1. 在resources目录下新建sql目录，创建init\.sql文件，编写表结构初始化SQL：
        `\-\- 创建user表（适配实体类User）
CREATE TABLE IF NOT EXISTS user \(
    id INT PRIMARY KEY AUTO\_INCREMENT, \-\- 自增ID
    username VARCHAR\(50\) NOT NULL UNIQUE, \-\- 用户名（唯一）
    password VARCHAR\(100\) NOT NULL, \-\- 加密后的密码
    phone VARCHAR\(20\), \-\- 手机号（可选）
    createTime VARCHAR\(50\) \-\- 创建时间（字符串格式，简化处理）
\);`

2. 在application\.yml中添加SQL脚本初始化配置（spring\.datasource下）：`spring:
  datasource:
    \# 新增：初始化SQL脚本路径
    schema: classpath:sql/init\.sql
    \# 初始化时执行脚本
    initialization\-mode: always`

### 3\.4\.2 方式2：H2控制台手动创建表

1. 启动Spring Boot服务（后续步骤会讲解）；

2. 打开Mac浏览器，访问H2控制台：http://localhost:8080/h2\-console；

3. 控制台配置（默认与application\.yml一致）：


    - JDBC URL：jdbc:h2:mem:testdb；

    - Username：sa；

    - Password：空（若配置了密码则输入）；

    - 点击「Connect」，进入H2控制台。

4. 在控制台输入3\.4\.1中的SQL脚本，点击「Run」，即可创建user表。

说明：H2内存数据库的表和数据，在服务重启后会清空，适合开发、调试阶段；若需要持久化数据，可将数据库URL改为文件路径（如jdbc:h2:file:\~/testdb），具体可参考H2官方文档。

## 3\.5 项目启动与测试（Mac本地·全流程）

Spring Boot项目启动极其简单，类比Go项目运行main\.go，全程无需手动配置Tomcat，一键启动，测试步骤清晰可复现。

### 3\.5\.1 项目启动（3种方式，Mac适配）

#### 方式1：IDE启动（推荐，便捷）

1. 在IntelliJ IDEA中，找到com\.demo包下的启动类「UserRegisterApplication\.java」；

2. 右键点击启动类，选择「Run \&\#39;UserRegisterApplication\&\#39;」，启动服务；

3. 启动成功后，控制台会打印类似如下信息（关键信息标注）：
        `2026\-04\-20 15:30:00\.000  INFO 12345 \-\-\- \[  restartedMain\] com\.demo\.UserRegisterApplication         : Starting UserRegisterApplication using Java 1\.8\.0\_391 on Macbook\-Pro\.local with PID 12345
2026\-04\-20 15:30:00\.005  INFO 12345 \-\-\- \[  restartedMain\] com\.demo\.UserRegisterApplication         : No active profile set, falling back to 1 default profile: \&\#34;default\&\#34;
2026\-04\-20 15:30:01\.200  INFO 12345 \-\-\- \[  restartedMain\] o\.s\.b\.w\.embedded\.tomcat\.TomcatWebServer  : Tomcat initialized with port\(s\): 8080 \(http\)
2026\-04\-20 15:30:01\.210  INFO 12345 \-\-\- \[  restartedMain\] o\.apache\.catalina\.core\.StandardService   : Starting service \[Tomcat\]
2026\-04\-20 15:30:01\.211  INFO 12345 \-\-\- \[  restartedMain\] org\.apache\.catalina\.core\.StandardEngine  : Starting Servlet engine: \[Apache Tomcat/9\.0\.78\]
2026\-04\-20 15:30:01\.350  INFO 12345 \-\-\- \[  restartedMain\] o\.a\.c\.c\.C\.\[Tomcat\]\.\[localhost\]\.\[/\]       : Initializing Spring embedded WebApplicationContext
2026\-04\-20 15:30:01\.350  INFO 12345 \-\-\- \[  restartedMain\] w\.s\.c\.ServletWebServerApplicationContext : Root WebApplicationContext: initialization completed in 1345 ms
2026\-04\-20 15:30:01\.800  INFO 12345 \-\-\- \[  restartedMain\] com\.demo\.UserRegisterApplication         : Started UserRegisterApplication in 2\.5 seconds \(JVM running for 3\.0\)
\# 关键信息：Tomcat启动成功，端口8080；Spring Boot应用启动成功`

#### 方式2：终端命令启动（Mac终端）

1. 打开Mac终端，进入项目根目录（如cd \~/Documents/Code/SpringBoot/spring\-boot\-user\-register）；

2. 执行启动命令（使用项目自带的gradlew脚本）：
        `\./gradlew bootRun`

3. 等待启动完成，控制台打印信息与IDE启动一致，启动成功后，终端保持运行状态（关闭终端则服务停止）。

#### 方式3：打包启动（部署用，可选）

1. 终端进入项目根目录，执行打包命令：
        `\./gradlew build`

2. 打包完成后，在项目build/libs目录下生成jar包（如user\-register\-1\.0\-SNAPSHOT\.jar）；

3. 执行启动命令（类比Go编译生成二进制文件后运行）：
        `java \-jar build/libs/user\-register\-1\.0\-SNAPSHOT\.jar`

4. 启动成功后，即可访问接口，关闭终端则服务停止。

### 3\.5\.2 接口测试（Postman·Mac适配）

使用Postman测试注册、登录接口，验证功能正确性，类比Go项目使用Postman测试接口，步骤如下：

#### 3\.5\.2\.1 测试注册接口（POST /user/register）

1. 打开Postman，新建请求，请求方法选择POST，请求URL填写：http://localhost:8080/user/register；

2. 请求体选择「raw」，格式选择「JSON」，输入请求参数：
        `\{
    \&\#34;username\&\#34;: \&\#34;test123\&\#34;,
    \&\#34;password\&\#34;: \&\#34;123456\&\#34;,
    \&\#34;phone\&\#34;: \&\#34;13800138000\&\#34;
\}`

3. 点击「Send」，发送请求，查看响应结果：
        

    - 成功响应（用户名不存在）：`\{
        \&\#34;code\&\#34;: 200,
        \&\#34;msg\&\#34;: \&\#34;注册成功\&\#34;
    \}`

    - 失败响应（用户名已存在）：
                `\{
        \&\#34;code\&\#34;: 400,
        \&\#34;msg\&\#34;: \&\#34;用户名已存在，注册失败\&\#34;
    \}`

4. 查看控制台日志（AOP切面打印），确认日志正常输出：
        `\[2026\-04\-20 15:35:00\] 接口请求：URL=http://localhost:8080/user/register, 方法=POST, 接口类=com\.demo\.controller\.UserController, 接口方法=register
\[2026\-04\-20 15:35:00\] 接口响应：响应结果=\{code=200, msg=注册成功\}`

#### 3\.5\.2\.2 测试登录接口（POST /user/login）

1. 新建请求，请求方法选择POST，请求URL填写：http://localhost:8080/user/login；

2. 请求体选择「raw」，格式选择「JSON」，输入请求参数（使用注册成功的用户名和密码）：
        `\{
    \&\#34;username\&\#34;: \&\#34;test123\&\#34;,
    \&\#34;password\&\#34;: \&\#34;123456\&\#34;
\}`

3. 点击「Send」，发送请求，查看响应结果：
        

    - 成功响应（账号密码正确）：
                `\{
        \&\#34;code\&\#34;: 200,
        \&\#34;msg\&\#34;: \&\#34;登录成功\&\#34;
    \}`

    - 失败响应（账号密码错误）：
                `\{
        \&\#34;code\&\#34;: 400,
        \&\#34;msg\&\#34;: \&\#34;用户名或密码错误，登录失败\&\#34;
    \}`

4. 查看H2控制台，确认用户数据已正确插入（访问http://localhost:8080/h2\-console，执行查询SQL：select \* from user）。

### 3\.5\.3 常见问题排查（Mac本地）

启动或测试过程中遇到问题，可参考以下排查方法，类比Go项目排查问题的思路：

- 端口冲突：控制台提示“Address already in use”，修改application\.yml中的server\.port（如改为8081），重启服务；

- 数据库表不存在：接口返回500异常，检查init\.sql脚本是否配置正确，或手动在H2控制台创建表；

- 注解报错：lombok注解报错，检查IDEA是否安装lombok插件，build\.gradle\.kts是否添加lombok依赖；

- 接口访问404：检查Controller类的@RequestMapping、@PostMapping注解路径是否正确，启动类是否在根包下；

- H2控制台无法访问：检查application\.yml中spring\.h2\.console\.enabled是否为true，服务是否启动成功。

## 3\.6 项目打包与Docker容器化部署（Mac本地）

企业级项目通常会使用Docker容器化部署，简化部署流程，类比Go项目的Docker部署，本部分讲解Mac本地Docker部署Spring Boot项目的全流程，步骤清晰可复现。

### 3\.6\.1 前提准备（Mac Docker安装）

1. 下载Mac版Docker：访问Docker官网（https://www\.docker\.com/products/docker\-desktop/），下载并安装；

2. 安装完成后，启动Docker（启动后，Mac状态栏会出现Docker图标）；

3. 验证Docker是否安装成功：打开终端，输入`docker \-\-version`，出现类似如下信息即为正常：
        `Docker version 25\.0\.3, build 4debf41`

### 3\.6\.2 编写Dockerfile（项目根目录）

在项目根目录下新建Dockerfile文件（无后缀），编写Docker镜像构建脚本，类比Go项目的Dockerfile：

```dockerfile
# 基础镜像：使用Java 8镜像（与本地JDK版本一致）
FROM openjdk:8-jdk-alpine

# 作者信息（可选）
MAINTAINER demo <demo@163.com>

# 复制项目打包后的jar包到容器中（jar包名称需与build/libs下的jar包一致）
COPY build/libs/user-register-1.0-SNAPSHOT.jar /app/user-register.jar

# 暴露端口（与application.yml中的server.port一致）
EXPOSE 8080

# 容器启动命令（启动Spring Boot应用）
ENTRYPOINT ["java", "-jar", "/app/user-register.jar"]
```

说明：

- 基础镜像选择openjdk:8\-jdk\-alpine，体积小，适合容器化部署；

- COPY命令：将本地打包后的jar包复制到容器的/app目录下；

- EXPOSE命令：暴露容器的8080端口，便于外部访问；

- ENTRYPOINT命令：容器启动时执行的命令，启动Spring Boot应用。

### 3\.6\.3 构建Docker镜像（Mac终端）

1. 终端进入项目根目录，先执行打包命令，生成jar包：
        `\./gradlew build`

2. 执行Docker镜像构建命令（镜像名称自定义，如user\-register:v1\.0）：
        `docker build \-t user\-register:v1\.0 \.`说明：命令末尾的“\.”表示当前目录（Dockerfile所在目录），\-t用于指定镜像名称和版本。

3. 构建成功后，查看镜像：
        

> （注：文档部分内容可能由 AI 生成）
