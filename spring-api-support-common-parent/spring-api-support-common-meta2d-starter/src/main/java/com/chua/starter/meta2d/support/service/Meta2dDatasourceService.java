package com.chua.starter.meta2d.support.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.starter.meta2d.support.datasource.Meta2dDataProvider;
import com.chua.starter.meta2d.support.datasource.Meta2dDataProviderRegistry;
import com.chua.starter.meta2d.support.datasource.Meta2dRpcResult;
import com.chua.starter.meta2d.support.datasource.Meta2dTelemetryPoint;
import com.chua.starter.meta2d.support.entity.Meta2dBinding;
import com.chua.starter.meta2d.support.entity.Meta2dDatasource;
import com.chua.starter.meta2d.support.entity.Meta2dProject;
import com.chua.starter.meta2d.support.mapper.Meta2dDatasourceMapper;
import com.chua.starter.meta2d.support.mapper.Meta2dProjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Meta2D 数据源台账与数据面取值业务。
 *
 * <p>台账 CRUD 只处理台账本身；真正的取数/下发委托给 {@link Meta2dDataProvider}。
 * 令牌列永不回传明文：查询一律走 {@link Meta2dDatasource#desensitized()}，
 * 更新时收到掩码值视为「保持原值」。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Meta2dDatasourceService {

    /** 状态：启用 */
    public static final int STATUS_ENABLED = 1;

    /** 数据源台账 Mapper */
    private final Meta2dDatasourceMapper datasourceMapper;

    /** 画布工程 Mapper：删除数据源前检查引用 */
    private final Meta2dProjectMapper projectMapper;

    /** 数据面注册表 */
    private final Meta2dDataProviderRegistry providerRegistry;

    /**
     * 分页查询数据源（令牌已脱敏）。
     *
     * @param page    分页参数
     * @param keyword 名称关键字，可空
     * @param type    类型，可空
     * @return 分页结果
     */
    public Page<Meta2dDatasource> page(Page<Meta2dDatasource> page, String keyword, String type) {
        Page<Meta2dDatasource> result = datasourceMapper.selectPage(page,
                Wrappers.<Meta2dDatasource>lambdaQuery()
                        .like(StringUtils.hasText(keyword), Meta2dDatasource::getMeta2dDatasourceName, keyword)
                        .eq(StringUtils.hasText(type), Meta2dDatasource::getMeta2dDatasourceType, type)
                        .orderByDesc(Meta2dDatasource::getUpdateTime));
        result.setRecords(result.getRecords().stream().map(Meta2dDatasource::desensitized).toList());
        return result;
    }

    /**
     * 查询全部启用数据源（画布选择下拉用，令牌已脱敏）。
     *
     * @return 数据源列表
     */
    public List<Meta2dDatasource> listEnabled() {
        return datasourceMapper.selectList(Wrappers.<Meta2dDatasource>lambdaQuery()
                        .eq(Meta2dDatasource::getMeta2dDatasourceStatus, STATUS_ENABLED)
                        .orderByAsc(Meta2dDatasource::getMeta2dDatasourceName))
                .stream().map(Meta2dDatasource::desensitized).toList();
    }

    /**
     * 查询单个数据源（令牌已脱敏）。
     *
     * @param datasourceId 数据源 ID
     * @return 数据源，不存在返回 null
     */
    public Meta2dDatasource get(String datasourceId) {
        Meta2dDatasource datasource = datasourceMapper.selectById(datasourceId);
        return datasource == null ? null : datasource.desensitized();
    }

    /**
     * 保存数据源（新建或更新）。
     *
     * @param input 前端提交的数据源；令牌为掩码时保持原值
     * @return 保存后的数据源（令牌已脱敏）
     */
    @Transactional(rollbackFor = Exception.class)
    public Meta2dDatasource save(Meta2dDatasource input) {
        if (!StringUtils.hasText(input.getMeta2dDatasourceName())) {
            throw new IllegalArgumentException("数据源名称不能为空");
        }
        String type = input.getMeta2dDatasourceType();
        if (!providerRegistry.supports(type)) {
            throw new IllegalArgumentException("不支持的数据源类型：" + type
                    + "，可用类型：" + String.join(" / ", providerRegistry.types()));
        }
        boolean creating = !StringUtils.hasText(input.getMeta2dDatasourceId());
        Meta2dDatasource target = creating ? new Meta2dDatasource()
                : datasourceMapper.selectById(input.getMeta2dDatasourceId());
        if (target == null) {
            throw new IllegalArgumentException("数据源不存在：" + input.getMeta2dDatasourceId());
        }
        target.setMeta2dDatasourceName(input.getMeta2dDatasourceName().trim());
        target.setMeta2dDatasourceType(type);
        target.setMeta2dDatasourceBaseUrl(trimToNull(input.getMeta2dDatasourceBaseUrl()));
        target.setMeta2dDatasourceDeviceId(trimToNull(input.getMeta2dDatasourceDeviceId()));
        target.setMeta2dDatasourceRemark(input.getMeta2dDatasourceRemark());
        target.setMeta2dDatasourceStatus(input.getMeta2dDatasourceStatus() == null
                ? STATUS_ENABLED : input.getMeta2dDatasourceStatus());
        // 掩码代表「不修改令牌」：页面拿不到原值，回传的只能是掩码。
        String token = input.getMeta2dDatasourceToken();
        if (!Meta2dDatasource.DESENSITIZED_TOKEN.equals(token)) {
            target.setMeta2dDatasourceToken(trimToNull(token));
        }
        if (creating) {
            datasourceMapper.insert(target);
        } else {
            datasourceMapper.updateById(target);
        }
        return target.desensitized();
    }

    /**
     * 删除数据源；被画布工程引用时拒绝。
     *
     * @param datasourceId 数据源 ID
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean remove(String datasourceId) {
        if (datasourceMapper.selectById(datasourceId) == null) {
            return false;
        }
        long referenced = projectMapper.selectCount(Wrappers.<Meta2dProject>lambdaQuery()
                .eq(Meta2dProject::getMeta2dProjectDatasourceId, datasourceId));
        if (referenced > 0) {
            throw new IllegalArgumentException("该数据源仍被 " + referenced + " 张画布引用，请先改用其它数据源");
        }
        return datasourceMapper.deleteById(datasourceId) > 0;
    }

    /**
     * 读取某数据源的最新遥测。
     *
     * @param datasourceId 数据源 ID
     * @return 遥测点列表
     */
    public List<Meta2dTelemetryPoint> telemetry(String datasourceId) {
        Meta2dDatasource datasource = requireDatasource(datasourceId);
        Meta2dDataProvider provider = providerRegistry.require(datasource);
        return provider.telemetry(datasource);
    }

    /**
     * 通过数据源下发控制命令。
     *
     * @param datasourceId 数据源 ID
     * @param method       方法名
     * @param params       参数
     * @return 下发结果
     */
    public Meta2dRpcResult rpc(String datasourceId, String method, Object params) {
        Meta2dDatasource datasource = requireDatasource(datasourceId);
        Meta2dDataProvider provider = providerRegistry.require(datasource);
        return provider.rpc(datasource, method, params);
    }

    /**
     * 列出可用数据源类型。
     *
     * @return 类型名列表
     */
    public List<String> types() {
        return providerRegistry.types();
    }

    /**
     * 取台账行并要求存在且启用。
     *
     * @param datasourceId 数据源 ID
     * @return 台账行
     */
    private Meta2dDatasource requireDatasource(String datasourceId) {
        if (!StringUtils.hasText(datasourceId)) {
            throw new IllegalArgumentException("缺少数据源 ID");
        }
        Meta2dDatasource datasource = datasourceMapper.selectById(datasourceId);
        if (datasource == null) {
            throw new IllegalArgumentException("数据源不存在：" + datasourceId);
        }
        if (!Integer.valueOf(STATUS_ENABLED).equals(datasource.getMeta2dDatasourceStatus())) {
            throw new IllegalArgumentException("数据源已停用：" + datasource.getMeta2dDatasourceName());
        }
        return datasource;
    }

    /**
     * 去空白并把空串折成 null。
     *
     * @param value 原值
     * @return 归一结果
     */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
