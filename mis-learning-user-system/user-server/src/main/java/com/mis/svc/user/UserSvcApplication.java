package com.mis.svc.user;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * user-server SpringBoot启动类
 *
 * <p>@SpringBootApplication 原理（覆盖PRD第8章SpringBoot Starter自动装配底层原理）：
 * 1. @SpringBootConfiguration：标注此为SpringBoot配置类（等价于@Configuration）
 * 2. @EnableAutoConfiguration：开启自动装配——SpringBoot启动时扫描classpath下所有
 *    META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports文件，
 *    自动实例化满足@Conditional条件的配置类，无需手动@Bean声明
 * 3. @ComponentScan：自动扫描 com.mis.svc.user 包及子包下所有@Service/@Mapper/@GrpcService等注解类，
 *    注册到Spring IoC容器
 *
 * <p>启动时自动装配的关键Starter（对应PRD第8章）：
 * - grpc-spring-boot-starter：扫描@GrpcService，创建gRPC服务器并监听grpc.server.port
 * - spring-boot-starter-web：创建内嵌Tomcat，监听server.port（HTTP健康检查）
 * - mybatis-spring-boot-starter：扫描@Mapper，创建SqlSessionFactory和MapperProxy Bean
 * - spring-boot-starter-jdbc：读取spring.datasource配置，创建H2 DataSource Bean
 *
 * <p>对应公司生产：TodoSvcApplication / AccountSvcApplication 完全一致
 */
@SpringBootApplication
@Slf4j
public class UserSvcApplication {

  public static void main(String[] args) {
    SpringApplication.run(UserSvcApplication.class, args);
    log.info("UserSvcApplication started successfully");
  }
}
