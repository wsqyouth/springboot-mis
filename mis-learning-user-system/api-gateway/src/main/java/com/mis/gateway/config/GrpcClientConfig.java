package com.mis.gateway.config;

import com.mis.api.user.v1.UserServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * gRPC客户端Stub配置类 — 公司原生BlockingStub注入写法
 *
 * <p>说明（对应PRD第5章gRPC Stub客户端配置）：
 * 1. 手动创建 ManagedChannel + BlockingStub，注册为Spring Bean
 * 2. 无注册中心，硬编码IP+Port服务发现（从application.yml读取）
 * 3. Controller通过@RequiredArgsConstructor自动注入BlockingStub使用
 *
 * <p>ManagedChannel 原理：
 *   - gRPC底层TCP连接池管理器，维护到 user-server 的长连接
 *   - ManagedChannelBuilder.forAddress(host, port)：指定目标服务地址
 *   - .usePlaintext()：明文传输（学习项目，生产环境应使用TLS加密）
 *   - .build()：创建通道，此时不立即建立连接，首次RPC调用时才真正连接
 *
 * <p>BlockingStub 原理：
 *   - 同步阻塞式RPC客户端，调用时线程阻塞等待响应返回
 *   - 适合网关→下游的同步请求-响应模式（公司原生使用模式）
 *   - 对比：FutureStub=异步Future，AsyncStub=异步回调
 *
 * <p>服务发现说明（对应PRD第10章硬编码服务发现）：
 *   公司生产：服务地址由配置中心/K8s Service DNS提供
 *   本学习项目：直接写到 application.yml，无Nacos/Consul等注册中心
 *
 * <p>对应公司生产：所有网关服务的gRPC Client配置类，完全一致的写法
 */
@Configuration
@Slf4j
public class GrpcClientConfig {

  /**
   * user-server gRPC服务地址，从配置文件读取
   *
   * <p>配置路径：grpc.user-server.address（application-dev.yml）
   * dev环境值：127.0.0.1
   * Docker部署：容器名（docker-compose service name）
   */
  @Value("${grpc.user-server.address}")
  private String userServerAddress;

  /**
   * user-server gRPC服务端口，从配置文件读取
   *
   * <p>配置路径：grpc.user-server.port（application-dev.yml）
   * dev环境值：9090（对应user-server的grpc.server.port）
   */
  @Value("${grpc.user-server.port}")
  private int userServerPort;

  /**
   * 创建UserServiceBlockingStub Bean，注入Spring IoC容器
   *
   * <p>说明：
   * 此Bean由Spring单例管理，所有需要调用user-server的Controller共享此Stub
   * BlockingStub本身线程安全，可被多个Controller并发使用
   *
   * @return UserServiceBlockingStub 可直接调用所有UserService gRPC方法的同步客户端
   */
  @Bean
  public UserServiceGrpc.UserServiceBlockingStub userServiceBlockingStub() {
    log.info(
        "initializing UserServiceBlockingStub, target: {}:{}", userServerAddress, userServerPort);

    // 创建gRPC通道（公司原生ManagedChannel配置写法）
    ManagedChannel channel =
        ManagedChannelBuilder.forAddress(userServerAddress, userServerPort)
            // 明文传输，学习项目不配置TLS（生产环境应用useTransportSecurity()）
            .usePlaintext()
            .build();

    // 通过通道创建阻塞Stub，注入容器，Controller通过@RequiredArgsConstructor自动注入
    return UserServiceGrpc.newBlockingStub(channel);
  }
}
