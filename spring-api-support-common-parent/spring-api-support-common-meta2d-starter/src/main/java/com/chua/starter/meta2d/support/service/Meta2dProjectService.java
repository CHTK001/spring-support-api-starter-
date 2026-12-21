package com.chua.starter.meta2d.support.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.json.Json;
import com.chua.starter.meta2d.support.datasource.Meta2dDataProviderRegistry;
import com.chua.starter.meta2d.support.entity.Meta2dBinding;
import com.chua.starter.meta2d.support.entity.Meta2dDatasource;
import com.chua.starter.meta2d.support.entity.Meta2dProject;
import com.chua.starter.meta2d.support.mapper.Meta2dBindingMapper;
import com.chua.starter.meta2d.support.mapper.Meta2dDatasourceMapper;
import com.chua.starter.meta2d.support.mapper.Meta2dProjectMapper;
import com.chua.starter.meta2d.support.model.Meta2dProjectSaveRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * Meta2D 画布工程业务。
 *
 * <p>保存时做三件事：① 校验数据源类型在注册表内（避免存下一个永远读不到数据的工程）；
 * ② 按画布 JSON 顶层 {@code pens} 数组回写图元数；③ 发布时把当前画布复制一份快照，
 * 让线上展示与编辑互不影响。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Meta2dProjectService {

    /** 状态：草稿 */
    public static final int STATUS_DRAFT = 0;

    /** 状态：已发布 */
    public static final int STATUS_PUBLISHED = 1;

    /** 状态：归档 */
    public static final int STATUS_ARCHIVED = 2;

    /** 画布 JSON 体量上限（16 MiB）：超过说明把图片 base64 塞进了图纸，应改用文件桶 */
    private static final int MAX_DATA_BYTES = 16 * 1024 * 1024;

    /** 画布工程 Mapper */
    private final Meta2dProjectMapper projectMapper;

    /** 图元绑定 Mapper */
    private final Meta2dBindingMapper bindingMapper;

    /** 数据源台账 Mapper */
    private final Meta2dDatasourceMapper datasourceMapper;

    /** 数据面注册表：校验类型是否登记 */
    private final Meta2dDataProviderRegistry providerRegistry;

    /**
     * 分页查询画布工程。
     *
     * @param page      分页参数
     * @param keyword   名称关键字，可空
     * @param category  分类，可空
     * @param status    状态，可空
     * @return 分页结果（不含画布 JSON，减少传输体量）
     */
    public Page<Meta2dProject> page(Page<Meta2dProject> page, String keyword, String category, Integer status) {
        return projectMapper.selectPage(page, Wrappers.<Meta2dProject>lambdaQuery()
                .select(Meta2dProject.class, field -> !"meta2d_project_data".equals(field.getColumn())
                        && !"meta2d_project_published_data".equals(field.getColumn()))
                .like(StringUtils.hasText(keyword), Meta2dProject::getMeta2dProjectName, keyword)
                .eq(StringUtils.hasText(category), Meta2dProject::getMeta2dProjectCategory, category)
                .eq(status != null, Meta2dProject::getMeta2dProjectStatus, status)
                .orderByDesc(Meta2dProject::getUpdateTime));
    }

    /**
     * 查询单个工程（含画布 JSON）。
     *
     * @param projectId 工程 ID
     * @return 工程，不存在返回 null
     */
    public Meta2dProject get(String projectId) {
        return projectMapper.selectById(projectId);
    }

    /**
     * 保存工程（新建或更新）。
     *
     * @param request 保存请求
     * @return 保存后的工程（含 ID）
     */
    @Transactional(rollbackFor = Exception.class)
    public Meta2dProject save(Meta2dProjectSaveRequest request) {
        if (!StringUtils.hasText(request.getMeta2dProjectName())) {
            throw new IllegalArgumentException("工程名称不能为空");
        }
        requireDatasource(request.getMeta2dProjectDatasourceId());
        String data = request.getMeta2dProjectData();
        if (data != null && data.length() > MAX_DATA_BYTES) {
            throw new IllegalArgumentException("画布数据超过 16 MiB，请把大图上传到文件桶后引用地址");
        }

        boolean creating = !StringUtils.hasText(request.getMeta2dProjectId());
        Meta2dProject project = creating ? new Meta2dProject() : projectMapper.selectById(request.getMeta2dProjectId());
        if (project == null) {
            throw new IllegalArgumentException("工程不存在：" + request.getMeta2dProjectId());
        }
        project.setMeta2dProjectName(request.getMeta2dProjectName().trim());
        project.setMeta2dProjectCategory(request.getMeta2dProjectCategory());
        project.setMeta2dProjectRemark(request.getMeta2dProjectRemark());
        project.setMeta2dProjectDatasourceId(request.getMeta2dProjectDatasourceId());
        project.setMeta2dProjectDatasourceType(datasourceType(request.getMeta2dProjectDatasourceId()));
        project.setMeta2dProjectWidth(request.getMeta2dProjectWidth());
        project.setMeta2dProjectHeight(request.getMeta2dProjectHeight());
        if (data != null) {
            project.setMeta2dProjectData(data);
            project.setMeta2dProjectPenCount(countPens(data));
        }
        if (creating) {
            project.setMeta2dProjectStatus(STATUS_DRAFT);
            project.setMeta2dProjectPublishVersion(0);
            projectMapper.insert(project);
        } else {
            projectMapper.updateById(project);
        }
        return project;
    }

    /**
     * 发布工程：把当前画布复制为线上快照并把版本号自增。
     *
     * @param projectId 工程 ID
     * @return 发布后的工程
     */
    @Transactional(rollbackFor = Exception.class)
    public Meta2dProject publish(String projectId) {
        Meta2dProject project = projectMapper.selectById(projectId);
        if (project == null) {
            throw new IllegalArgumentException("工程不存在：" + projectId);
        }
        String data = project.getMeta2dProjectData();
        if (!StringUtils.hasText(data)) {
            throw new IllegalArgumentException("画布为空，无法发布");
        }
        int nextVersion = (project.getMeta2dProjectPublishVersion() == null
                ? 0 : project.getMeta2dProjectPublishVersion()) + 1;
        project.setMeta2dProjectPublishedData(data);
        project.setMeta2dProjectPublishVersion(nextVersion);
        project.setMeta2dProjectStatus(STATUS_PUBLISHED);
        projectMapper.updateById(project);
        return project;
    }

    /**
     * 删除工程并级联删除其绑定。
     *
     * @param projectId 工程 ID
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean remove(String projectId) {
        Meta2dProject project = projectMapper.selectById(projectId);
        if (project == null) {
            return false;
        }
        long bindings = bindingMapper.delete(Wrappers.<Meta2dBinding>lambdaQuery()
                .eq(Meta2dBinding::getMeta2dBindingProjectId, projectId));
        int removed = projectMapper.deleteById(projectId);
        log.info("[meta2d] 删除工程 {}，级联清理绑定 {} 条", projectId, bindings);
        return removed > 0;
    }

    /**
     * 查询工程的图元绑定。
     *
     * @param projectId 工程 ID
     * @return 绑定列表，按排序号升序
     */
    public List<Meta2dBinding> listBindings(String projectId) {
        return bindingMapper.selectList(Wrappers.<Meta2dBinding>lambdaQuery()
                .eq(Meta2dBinding::getMeta2dBindingProjectId, projectId)
                .orderByAsc(Meta2dBinding::getMeta2dBindingSort));
    }

    /**
     * 全量替换工程的图元绑定（前端一次提交整张画布的绑定）。
     *
     * <p>用「先清后写」而不是逐条 diff：画布绑定是整体语义，局部合并会让删掉的图元
     * 残留绑定并继续轮询一个不存在的图元。</p>
     *
     * @param projectId 工程 ID
     * @param bindings  新的绑定列表
     * @return 写入条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int replaceBindings(String projectId, List<Meta2dBinding> bindings) {
        if (projectMapper.selectById(projectId) == null) {
            throw new IllegalArgumentException("工程不存在：" + projectId);
        }
        bindingMapper.delete(Wrappers.<Meta2dBinding>lambdaQuery()
                .eq(Meta2dBinding::getMeta2dBindingProjectId, projectId));
        if (bindings == null || bindings.isEmpty()) {
            return 0;
        }
        int sort = 0;
        for (Meta2dBinding binding : bindings) {
            if (!StringUtils.hasText(binding.getMeta2dBindingPenId())) {
                throw new IllegalArgumentException("绑定缺少图元 ID");
            }
            if (!StringUtils.hasText(binding.getMeta2dBindingKey())) {
                throw new IllegalArgumentException("绑定缺少数据点标识（图元 " + binding.getMeta2dBindingPenId() + "）");
            }
            String mode = binding.getMeta2dBindingMode();
            if (!"telemetry".equals(mode) && !"rpc".equals(mode)) {
                throw new IllegalArgumentException("绑定模式只能是 telemetry 或 rpc（图元 "
                        + binding.getMeta2dBindingPenId() + "）");
            }
            binding.setMeta2dBindingId(null);
            binding.setMeta2dBindingProjectId(projectId);
            binding.setMeta2dBindingSort(sort++);
            bindingMapper.insert(binding);
        }
        return sort;
    }

    /**
     * 校验数据源存在并返回其类型。
     *
     * @param datasourceId 数据源 ID
     * @return 数据源类型
     */
    private String datasourceType(String datasourceId) {
        Meta2dDatasource datasource = requireDatasource(datasourceId);
        return datasource.getMeta2dDatasourceType();
    }

    /**
     * 校验数据源台账行与类型。
     *
     * @param datasourceId 数据源 ID
     * @return 台账行
     */
    private Meta2dDatasource requireDatasource(String datasourceId) {
        if (!StringUtils.hasText(datasourceId)) {
            throw new IllegalArgumentException("请先选择数据源");
        }
        Meta2dDatasource datasource = datasourceMapper.selectById(datasourceId);
        if (datasource == null) {
            throw new IllegalArgumentException("数据源不存在：" + datasourceId);
        }
        if (!providerRegistry.supports(datasource.getMeta2dDatasourceType())) {
            throw new IllegalArgumentException("数据源类型未登记：" + datasource.getMeta2dDatasourceType()
                    + "，可用类型：" + String.join(" / ", providerRegistry.types()));
        }
        return datasource;
    }

    /**
     * 从画布 JSON 顶层读取图元数量。
     *
     * <p>只解析顶层 {@code pens}，不解构图元内容；解析失败按 0 计数（画布仍可保存，
     * 前端有能力自校验结构）。</p>
     *
     * @param data 画布 JSON
     * @return 图元数
     */
    @SuppressWarnings("unchecked")
    private int countPens(String data) {
        try {
            Map<String, Object> map = Json.<Map<String, Object>>fromJson(data, Map.class);
            Object pens = map == null ? null : map.get("pens");
            return pens instanceof List<?> list ? list.size() : 0;
        } catch (RuntimeException e) {
            log.debug("[meta2d] 画布 JSON 解析失败，图元数按 0 记录：{}", e.getMessage());
            return 0;
        }
    }
}
