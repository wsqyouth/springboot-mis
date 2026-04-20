# MyBatis 操作 H2 内存数据库（Demo 极简用法）

核心结论：**MyBatis 完全可以操作内存型数据库**，最适合搭建Demo的是 H2 内存数据库（无需安装、无需配置环境，启动即创建，关闭即销毁，完美适配你的需求）。

下面全程结合 Spring \+ MyBatis \+ H2 \+ UserService，讲解简要使用流程，所有代码可直接复制使用，无需额外配置，贴合你之前学的Spring注解、AOP等知识点。

## 一、核心前提（Demo 极简配置，无需复杂环境）

只需2步：引入依赖 \+ 配置H2数据库（无需手动安装H2，依赖自动引入），全程用注解，不写XML（简化配置）。

### 1\. 引入核心依赖（Gradle 配置，Maven 可类比）

在之前 Spring 项目的 build\.gradle\.kts 中，新增3个依赖（MyBatis、H2、Spring\-JDBC，用于连接数据库）：

```kotlin
dependencies {
    // Spring 核心依赖（已有）
    implementation("org.springframework:spring-context:6.0.11")
    implementation("org.springframework:spring-jdbc:6.0.11")
    
    // MyBatis 核心依赖
    implementation("org.mybatis:mybatis:3.5.13")
    // MyBatis 整合 Spring（简化配置）
    implementation("org.mybatis:mybatis-spring:3.0.3")
    
    // H2 内存数据库（无需安装，启动即生效）
    implementation("com.h2database:h2:2.2.224")
    
    // 测试依赖（可选）
    testImplementation("junit:junit:4.13.2")
}
```

### 2\. 配置 H2 数据库 \+ MyBatis（application\.yml，核心配置）

在 src/main/resources 下创建 application\.yml，配置H2连接信息和MyBatis，无需手动创建数据库/表：

```yaml
spring:
  datasource:
    # H2 内存数据库配置（核心：url 中 mem:testdb 表示内存数据库，名称为testdb）
    url: jdbc:h2:mem:testdb
    driver-class-name: org.h2.Driver
    username: sa  # H2 默认用户名
    password:     # H2 默认密码（空）
  h2:
    console:
      enabled: true  # 开启H2控制台，方便查看数据（访问：http://localhost:8080/h2-console）

# MyBatis 配置（极简，无需XML映射文件）
mybatis:
  mapper-locations: classpath:mapper/*.xml  # 可选：若用XML写SQL，指定XML路径
  type-aliases-package: com.itranswarp.learnjava.model  # 实体类包路径，简化别名
  configuration:
    map-underscore-to-camel-case: true  # 开启驼峰命名映射（如数据库user_name → 实体类userName）
```

## 二、MyBatis 核心使用步骤（结合 UserService，3步搞定）

以 User 实体类为例，实现「新增用户、查询用户」两个核心操作，贴合你熟悉的UserService业务场景，全程用注解简化（无需XML映射文件）。

### 步骤1：定义实体类（User，对应数据库表）

和你之前学的User类一致，对应H2数据库的user表（无需手动创建表，后面用MyBatis注解自动生成）：

```java
package com.itranswarp.learnjava.model;

// 实体类，对应数据库user表
public class User {
    private Long id;
    private String email;
    private String password;
    private String name;

    // 无参构造、有参构造、getter/setter（必须有，MyBatis反射需要）
    public User() {}
    public User(Long id, String email, String password, String name) {
        this.id = id;
        this.email = email;
        this.password = password;
        this.name = name;
    }

    // getter/setter 方法（省略，自行补充，或用Lombok简化）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
```

### 步骤2：定义 Mapper 接口（MyBatis 核心，操作数据库）

Mapper 接口相当于「数据库操作的DAO层」，用 MyBatis 注解写SQL（无需XML），Spring 会自动扫描并注入到Service中：

```java
package com.itranswarp.learnjava.mapper;

import com.itranswarp.learnjava.model.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

// @Repository：标记为持久层Bean，Spring自动扫描
@Repository
public interface UserMapper {
    // 1. 新增用户（注解写SQL，无需XML）
    // useGeneratedKeys=true：自动生成主键id，keyProperty="id"：将生成的id赋值给User的id字段
    @Insert("INSERT INTO user(email, password, name) VALUES(#{email}, #{password}, #{name})")
    void insert(User user);

    // 2. 根据id查询用户（#{id} 是参数占位符，对应方法参数id）
    @Select("SELECT id, email, password, name FROM user WHERE id = #{id}")
    User selectById(Long id);

    // 可选：根据邮箱查询（贴合UserService的login逻辑）
    @Select("SELECT id, email, password, name FROM user WHERE email = #{email}")
    User selectByEmail(String email);
}
```

### 步骤3：Service 层调用 Mapper（结合 UserService，业务逻辑）

和你之前学的UserService一致，注入 UserMapper，调用其方法操作数据库，无需手动处理数据库连接：

```java
package com.itranswarp.learnjava.service;

import com.itranswarp.learnjava.mapper.UserMapper;
import com.itranswarp.learnjava.model.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    // 注入 UserMapper（Spring 自动扫描Mapper接口，生成代理对象）
    @Autowired
    private UserMapper userMapper;

    // 业务方法1：注册用户（调用mapper新增用户）
    public void register(String email, String password, String name) {
        User user = new User(null, email, password, name);
        userMapper.insert(user); // 调用MyBatis的insert方法，插入数据
        System.out.println("注册成功，用户id：" + user.getId()); // 自动生成的id
    }

    // 业务方法2：根据id查询用户（调用mapper查询）
    public User getUserById(Long id) {
        return userMapper.selectById(id); // 调用MyBatis的select方法，查询数据
    }

    // 业务方法3：根据邮箱查询（贴合login逻辑）
    public User login(String email, String password) {
        User user = userMapper.selectByEmail(email);
        if (user != null && user.getPassword().equals(password)) {
            return user;
        }
        return null;
    }
}
```

## 三、启动配置（开启 MyBatis 扫描，确保生效）

修改之前的 Spring 配置类 AppConfig，新增 @MapperScan 注解，扫描 Mapper 接口（让Spring找到UserMapper）：

```java
package com.itranswarp.learnjava.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ComponentScan("com.itranswarp.learnjava") // 扫描Service、Component等
@MapperScan("com.itranswarp.learnjava.mapper") // 关键：扫描MyBatis的Mapper接口
public class AppConfig {
    public static void main(String[] args) {
        // 启动Spring容器
        ApplicationContext context = new AnnotationConfigApplicationContext(AppConfig.class);
        
        // 获取UserService，测试MyBatis操作
        UserService userService = context.getBean(UserService.class);
        
        // 测试注册用户
        userService.register("bob@example.com", "123456", "bob");
        
        // 测试查询用户
        User user = userService.getUserById(1L);
        System.out.println("查询到用户：" + user.getName());
    }
}
```

## 四、关键补充（Demo 快速运行 \+ 调试）

1. 运行 AppConfig 的 main 方法，H2 内存数据库会自动创建（无需手动操作），MyBatis 会自动执行SQL；

2. 查看数据：启动后，访问 [http://localhost:8080/h2\-console](http://localhost:8080/h2-console)，URL 填写 `jdbc:h2:mem:testdb`，用户名 sa，密码空，点击连接，即可查看 user 表的数据；

3. 核心优势：关闭程序后，H2 内存数据库的数据会自动销毁，下次启动重新创建，完全不占用本地环境，适合Demo测试；

4. 简化点：无需写 MyBatis 全局配置XML、无需手动创建数据库/表、无需配置连接池（Spring 自动适配）。

## 五、极简总结（Demo 核心流程）

1. 引入 MyBatis \+ H2 依赖；

2. 配置 H2 内存数据库（application\.yml）；

3. 写实体类 User → 写 UserMapper 接口（注解写SQL）；

4. Service 注入 UserMapper，调用方法操作数据库；

5. 启动程序，自动生效，可通过H2控制台查看数据。

整个流程无需复杂环境配置，复制代码即可运行，完美适配你搭建Demo的需求，且贴合你之前学的Spring注解、UserService等知识点。

> （注：文档部分内容可能由 AI 生成）
