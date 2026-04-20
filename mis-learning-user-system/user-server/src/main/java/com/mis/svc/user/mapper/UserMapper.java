package com.mis.svc.user.mapper;

import com.mis.svc.user.entity.User;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 用户MyBatis持久层Mapper（H2内存数据库）
 *
 * <p>说明：
 * 1. @Mapper：mybatis-spring-boot-starter自动扫描此注解，将Mapper注册为Spring Bean
 *    无需手动配置SqlSession，直接通过@RequiredArgsConstructor注入使用
 * 2. 使用注解式SQL，无需XML映射文件，公司原生轻量级写法
 * 3. H2内存数据库特性：应用启动时通过schema.sql初始化表结构，关闭即销毁
 *
 * <p>对应公司生产：TodoMapper / AccountMapper 同款注解风格
 */
@Mapper
public interface UserMapper {

  /**
   * 插入用户记录
   *
   * <p>@Options(useGeneratedKeys=true, keyProperty="id")：
   * 告知MyBatis使用数据库自增主键，将生成的主键值回填到 user.id 字段
   * 调用后 user.getId() 可直接获取数据库生成的ID值
   */
  @Insert(
      "INSERT INTO t_user(username, email, password, deleted) "
          + "VALUES(#{username}, #{email}, #{password}, 0)")
  @Options(useGeneratedKeys = true, keyProperty = "id")
  void insert(User user);

  /**
   * 根据ID查询用户（过滤逻辑删除记录）
   *
   * <p>deleted=0 条件过滤：公司标准逻辑删除查询规范，确保已删除用户不被查出
   */
  @Select("SELECT id, username, email, password, deleted FROM t_user WHERE id=#{id} AND deleted=0")
  User selectById(@Param("id") Long id);

  /**
   * 根据邮箱查询用户（用于注册唯一性校验）
   *
   * <p>不过滤deleted：即使邮箱对应的账号已逻辑删除，也视为已注册（防止重复注册）
   */
  @Select("SELECT id, username, email, password, deleted FROM t_user WHERE email=#{email}")
  User selectByEmail(@Param("email") String email);

  /**
   * 根据邮箱和密码查询用户（用于登录校验）
   *
   * <p>deleted=0：只允许未删除的账号登录
   */
  @Select(
      "SELECT id, username, email, password, deleted FROM t_user "
          + "WHERE email=#{email} AND password=#{password} AND deleted=0")
  User selectByEmailAndPassword(@Param("email") String email, @Param("password") String password);

  /**
   * 分页查询用户列表（过滤逻辑删除记录）
   *
   * <p>说明：
   * LIMIT #{pageSize} OFFSET #{offset} — H2/MySQL分页写法
   * offset计算在Service层完成：(pageNum-1) * pageSize
   */
  @Select(
      "SELECT id, username, email, password, deleted FROM t_user "
          + "WHERE deleted=0 "
          + "ORDER BY id DESC "
          + "LIMIT #{pageSize} OFFSET #{offset}")
  List<User> selectPage(@Param("pageSize") int pageSize, @Param("offset") int offset);

  /**
   * 查询总用户数（过滤逻辑删除）
   *
   * <p>用于分页响应中的 total 字段计算
   */
  @Select("SELECT COUNT(*) FROM t_user WHERE deleted=0")
  int countAll();

  /**
   * 逻辑删除用户（更新deleted=1，不物理删除）
   *
   * <p>说明：
   * 公司标准逻辑删除，不执行DELETE语句，只将deleted字段置为1
   * 查询时通过 deleted=0 过滤，用户数据保留用于审计
   */
  @Update("UPDATE t_user SET deleted=1 WHERE id=#{id}")
  void logicDeleteById(@Param("id") Long id);
}
