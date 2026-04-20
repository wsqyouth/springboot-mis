package com.mis.svc.user.service;

import com.mis.common.util.PasswordUtil;
import com.mis.svc.user.entity.User;
import com.mis.svc.user.mapper.UserMapper;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 用户业务逻辑Service层
 *
 * <p>说明：
 * 1. 公司分层原则：所有业务逻辑（校验、加密、计算）在Service层实现
 * 2. Controller层只做请求接收、参数转换、Service调用、结果封装，不写业务逻辑
 * 3. @Service：Spring自动扫描注册为Bean，由grpc Controller通过@RequiredArgsConstructor注入
 * 4. @Slf4j：Lombok自动生成 private static final Logger log = LoggerFactory.getLogger(...)
 *    等同于Go项目中的 zap.L().Info() 日志风格
 * 5. @RequiredArgsConstructor：自动生成包含所有final字段的构造函数，配合Spring构造器注入
 *    等价于手写 public UserService(UserMapper userMapper) { this.userMapper = userMapper; }
 *
 * <p>对应公司生产：AccountService / TodoService 同款分层写法
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

  // 持久层Mapper，通过构造器注入（@RequiredArgsConstructor自动生成构造函数）
  private final UserMapper userMapper;

  /**
   * 用户注册业务逻辑
   *
   * <p>流程：
   * 1. 邮箱唯一性校验（包含已逻辑删除的账号，防止重复注册）
   * 2. 密码MD5加密后存储（生产环境应用BCrypt等慢哈希，此处学习演示）
   * 3. 插入数据库，回填自增ID（MyBatis useGeneratedKeys机制）
   *
   * @param user 来自PB请求转换的User实体（密码此时仍为明文）
   * @return 插入后带有数据库生成ID的User实体
   * @throws StatusRuntimeException gRPC标准异常，携带Status.ALREADY_EXISTS状态码
   */
  public User register(User user) {
    log.info("user register service, email:{}", user.getEmail());

    // 邮箱唯一性校验——业务规则：同一邮箱不能重复注册
    var exist = userMapper.selectByEmail(user.getEmail());
    if (exist != null) {
      // 抛出gRPC状态异常，对标公司标准错误处理：ALREADY_EXISTS = 邮箱已注册
      // gRPC框架自动将StatusRuntimeException转为gRPC错误响应返回给调用方
      throw new StatusRuntimeException(
          Status.ALREADY_EXISTS.withDescription("邮箱已注册: " + user.getEmail()));
    }

    // 密码加密——使用common-lib的工具类，业务层不直接依赖加密算法实现细节
    user.setPassword(PasswordUtil.md5Encrypt(user.getPassword()));

    // 插入数据库，MyBatis回填自增主键到 user.id
    userMapper.insert(user);
    log.info("user register success, userId:{}, email:{}", user.getId(), user.getEmail());
    return user;
  }

  /**
   * 用户登录校验
   *
   * <p>流程：
   * 1. 对前端传入的明文密码做MD5加密
   * 2. 用邮箱+加密密码查询数据库，匹配则登录成功
   *
   * @param email    登录邮箱
   * @param password 前端传入明文密码
   * @return 登录成功的User实体
   * @throws StatusRuntimeException gRPC标准异常，UNAUTHENTICATED = 邮箱或密码错误
   */
  public User login(String email, String password) {
    log.info("user login service, email:{}", email);
    var encryptedPassword = PasswordUtil.md5Encrypt(password);
    var user = userMapper.selectByEmailAndPassword(email, encryptedPassword);
    if (user == null) {
      throw new StatusRuntimeException(
          Status.UNAUTHENTICATED.withDescription("邮箱或密码错误"));
    }
    log.info("user login success, userId:{}", user.getId());
    return user;
  }

  /**
   * 根据ID查询单个用户详情
   *
   * @param userId 用户ID
   * @return User实体
   * @throws StatusRuntimeException gRPC标准异常，NOT_FOUND = 用户不存在
   */
  public User getById(Long userId) {
    log.info("get user by id, userId:{}", userId);
    var user = userMapper.selectById(userId);
    if (user == null) {
      throw new StatusRuntimeException(
          Status.NOT_FOUND.withDescription("用户不存在, userId: " + userId));
    }
    return user;
  }

  /**
   * 分页查询用户列表
   *
   * <p>说明：
   * offset = (pageNum - 1) * pageSize，SQL分页偏移量计算在Service层完成
   * 总数 countAll() 用于响应体分页信息（前端分页组件需要）
   *
   * @param pageNum  页码（从1开始）
   * @param pageSize 每页条数
   * @return 用户列表
   */
  public List<User> listUsers(int pageNum, int pageSize) {
    log.info("list users, pageNum:{}, pageSize:{}", pageNum, pageSize);
    // 分页参数边界校验
    int validPageNum = pageNum <= 0 ? 1 : pageNum;
    int validPageSize = pageSize <= 0 ? 10 : pageSize;
    int offset = (validPageNum - 1) * validPageSize;
    return userMapper.selectPage(validPageSize, offset);
  }

  /**
   * 查询用户总数（用于分页响应total字段）
   *
   * @return 总用户数（过滤逻辑删除）
   */
  public int countAll() {
    return userMapper.countAll();
  }

  /**
   * 逻辑删除用户
   *
   * <p>说明：公司标准逻辑删除，不物理删除数据，只将deleted字段置为1
   * 后续查询自动过滤deleted=1的记录
   *
   * @param userId 要删除的用户ID
   */
  public void deleteById(Long userId) {
    log.info("delete user by id, userId:{}", userId);
    userMapper.logicDeleteById(userId);
  }
}
