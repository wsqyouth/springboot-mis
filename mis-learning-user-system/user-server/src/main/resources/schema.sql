-- ============================================================
-- user-server H2内存数据库表结构初始化脚本
-- 说明：
--   1. Spring Boot 启动时自动执行此文件（spring.sql.init.schema-locations配置）
--   2. H2内存数据库特性：每次应用启动重新创建，应用关闭数据销毁
--   3. DROP TABLE IF EXISTS + CREATE TABLE — 确保重启时干净重建，不报错
--   4. 对标公司：生产DB用Flyway/Liquibase管理迁移，学习项目用schema.sql简化
-- ============================================================

DROP TABLE IF EXISTS t_user;

CREATE TABLE t_user
(
    -- 自增主键，H2内置AUTO_INCREMENT，对标MySQL的AUTO_INCREMENT
    id       BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '用户ID',
    -- 用户名，非空
    username VARCHAR(64) NOT NULL COMMENT '用户名',
    -- 邮箱，全局唯一索引
    email    VARCHAR(128) NOT NULL COMMENT '登录邮箱',
    -- 密码，MD5加密存储（32位十六进制字符串）
    password VARCHAR(64) NOT NULL COMMENT '加密密码',
    -- 逻辑删除标志：0=正常，1=已删除
    -- 公司标准逻辑删除字段，所有查询过滤 deleted=0 的记录
    deleted  TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标志 0-正常 1-已删除'
);

-- 邮箱唯一索引（用于注册唯一性校验查询性能）
CREATE UNIQUE INDEX idx_email ON t_user (email);
