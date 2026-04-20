package com.mis.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * api-gateway SpringBoot启动类
 *
 * <p>说明：
 * 1. 网关服务入口，监听HTTP端口（默认8888），接收REST请求
 * 2. 启动时自动装配spring-boot-starter-web（Tomcat+SpringMVC），处理@RestController
 * 3. GrpcClientConfig.@Bean 在此时创建UserServiceBlockingStub，建立到user-server的gRPC通道
 *
 * <p>启动顺序：
 * 1. 先启动 user-server（gRPC服务端，端口9090）
 * 2. 再启动 api-gateway（HTTP网关，端口8888）
 *    Gateway启动时会创建到user-server的gRPC Channel（但不会立即建立TCP连接）
 * 3. 发起HTTP请求，触发gRPC调用
 *
 * <p>对应公司生产：mis-admin-api 网关服务启动类，完全一致
 */
@SpringBootApplication
@Slf4j
public class GatewayApplication {

  public static void main(String[] args) {
    SpringApplication.run(GatewayApplication.class, args);
    log.info("GatewayApplication started successfully");
  }
}
