package com.chua.starter.server.support.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.entity.MsServerConfig;

import java.util.List;
import java.util.Map;

/**
 * 服务器系统配置服务
 * @author CH
 * @since 4.0.0
 */
public interface ServerConfigService {

    /**
     * 查询全部配置
     *
     * @return 配置列表
     */
    ReturnResult<List<MsServerConfig>> listAll();

    /**
     * 读取全部配置为扁平 映射（缺省合并默认值）
     *
     * @return key -> 值 映射
     */
    ReturnResult<Map<String, Object>> getConfigMap();

    /**
     * 保存配置（批量 upsert）
     *
     * @param map 配置键值
     * @return 结果
     */
    ReturnResult<Void> saveConfig(Map<String, Object> map);

    /**
     * 读取单个配置值（带默认）
     *
     * @param key      配置键
     * @param defValue 默认值
     * @return 配置值
     */
    String getString(String key, String defValue);

    /**
     * 读取布尔配置
     *
     * @param key      配置键
     * @param defValue 默认值
     * @return 布尔值
     */
    boolean getBoolean(String key, boolean defValue);

    /**
     * 读取整数配置
     *
     * @param key      配置键
     * @param defValue 默认值
     * @return 整数值
     */
    int getInt(String key, int defValue);

    /**
     * 删除单个配置（键不存在时视为成功，幂等）。
     *
     * <p>只删一行、不广播配置变更事件：调用方删的是「终端配色预设」这类
     * 与定时任务/连接参数无关的键，没有监听器需要据此重排。</p>
     *
     * @param key 配置键
     * @return 结果
     */
    ReturnResult<Void> deleteConfig(String key);

    /**
     * 读取原始字符串配置（不做类型解析，供业务模块保存自己的结构化配置）。
     *
     * <p>与 {@link #getString} 的区别：这里**只读库内值**，不合并本模块的
     * {@code DEFAULTS}（那份默认值只描述远程控制/SSH 相关键），键不存在或值为空
     * 时返回 {@code defValue}。</p>
     *
     * @param key      配置键
     * @param defValue 缺省值
     * @return 原始字符串
     */
    String getRawString(String key, String defValue);

    /**
     * 按前缀列出原始配置（键 → 原始值），供业务模块批量读取自有配置。
     *
     * <p>与 {@link #listAll} 的差别：只回本前缀下的行、不做类型解析、不合并默认值。</p>
     *
     * @param prefix 配置键前缀
     * @return 有序映射（按键升序）；无命中返回空映射
     */
    java.util.Map<String, String> listRawByPrefix(String prefix);

    /**
     * 写入原始字符串配置（键不存在则插入，存在则更新值；不校验值格式）。
     *
     * <p>供业务模块保存自有 JSON 配置，避免它们直连 {@code MsServerConfigMapper}
     * 穿透持久层（规则 R2）。与 {@link #saveConfig} 的差别：不做类型解析、不合并默认值，
     * 但同样发布配置变更事件。</p>
     *
     * @param key   配置键
     * @param value 原始值（通常为 JSON 字符串）
     * @param desc  配置说明（仅新建时写入）
     * @return 结果
     */
    ReturnResult<Void> putRaw(String key, String value, String desc);
}
