package com.mis.common.converter;

/**
 * 公司公共Converter抽象标记接口
 *
 * <p>说明：
 * 1. 公司所有Converter接口均继承此标记接口，便于统一管理和扫描
 * 2. 无需声明任何方法，仅作为类型标识
 * 3. MapStruct生成的Converter实现类会自动注入Spring容器，
 *    业务代码通过@RequiredArgsConstructor直接注入对应Converter接口使用
 *
 * <p>对应公司生产：mis-lib-common 中的 BaseConverter 标记接口
 */
public interface BaseConverter {}
