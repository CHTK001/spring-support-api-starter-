package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.account.common.ApiException;
import com.chua.starter.message.support.template.MessageTemplateService;
import com.chua.starter.message.support.entity.SysMessageTemplate;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.system.pojo.message.MessageTemplateVO;
import com.chua.starter.system.pojo.message.TemplatePreviewRequest;
import com.chua.starter.system.pojo.message.TemplatePreviewResponse;
import com.chua.starter.system.service.SysMessageTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.chua.common.support.utils.CollectionUtils;

/**
 * 消息模板服务实现 —— 账号侧统一模板库的代理门面。
 *
 * <p>模板的存储、判重、默认模板维护由账号侧 {@link MessageTemplateService} 统一负责，
 * 本类只做契约转换：对外保持 {@code /v2/message/template} 的历史端点与字段名，
 * 模板标识为模板库字符串 UUID；渲染统一走模板库的 {@code {{var}}} 占位语义。</p>
 *
 * @since 4.0.0.50
 * @author CH
 */
@Service
@RequiredArgsConstructor
public class SysMessageTemplateServiceImpl implements SysMessageTemplateService {

    /**
     * 内置变量：日期
     */
    private static final String VAR_DATE = "date";

    /**
     * 内置变量：时间
     */
    private static final String VAR_TIME = "time";

    /** 内置时间变量格式（不可变且线程安全，类级复用避免逐次渲染重解析） */
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    /**
     * 账号侧统一模板库服务
     */
    private final MessageTemplateService accountMessageTemplateService;

    @Override
    public IPage<MessageTemplateVO> pageForTemplate(Query<MessageTemplateVO> query, MessageTemplateVO template) {
        MessageTemplateVO condition = template == null ? emptyCondition() : template;
        List<MessageTemplateVO> filtered = new ArrayList<>(filter(listAll(), condition));
        filtered.sort(Comparator
                .comparing(MessageTemplateVO::sysMessageTemplateSort, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(MessageTemplateVO::sysMessageTemplateId, Comparator.nullsLast(Comparator.reverseOrder())));
        Page<MessageTemplateVO> page = query.createPage();
        page.setTotal(filtered.size());
        page.setRecords(slice(filtered, page));
        return page;
    }

    @Override
    public List<MessageTemplateVO> listForTemplate() {
        return listAll().stream()
                .filter(item -> item.sysMessageTemplateStatus() != null && item.sysMessageTemplateStatus() == 1)
                .collect(Collectors.toList());
    }

    @Override
    public ReturnResult<MessageTemplateVO> saveTemplate(MessageTemplateVO template) {
        if (null == template) {
            return ReturnResult.illegal("模板内容不能为空");
        }
        if (isTextPresent(template.sysMessageTemplateId())) {
            return ReturnResult.illegal("新增模板不能携带模板ID");
        }
        try {
            SysMessageTemplate saved = accountMessageTemplateService.save(template.toAccountTemplate());
            return ReturnResult.ok(MessageTemplateVO.from(saved));
        } catch (ApiException e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Boolean> updateTemplate(MessageTemplateVO template) {
        if (null == template || !isTextPresent(template.sysMessageTemplateId())) {
            return ReturnResult.error("模板ID不能为空");
        }
        try {
            accountMessageTemplateService.save(template.toAccountTemplate());
            return ReturnResult.ok(Boolean.TRUE);
        } catch (ApiException e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Override
    public ReturnResult<Boolean> deleteTemplate(List<String> ids) {
        if (null == ids || ids.isEmpty()) {
            return ReturnResult.illegal("模板ID不能为空");
        }
        boolean removed = false;
        for (String id : ids) {
            removed |= accountMessageTemplateService.delete(id);
        }
        return ReturnResult.of(removed);
    }

    @Override
    public ReturnResult<TemplatePreviewResponse> previewTemplate(TemplatePreviewRequest request) {
        if (null == request || !isTextPresent(request.sysMessageTemplateId())) {
            return ReturnResult.illegal("模板ID不能为空");
        }
        SysMessageTemplate template = accountMessageTemplateService.getById(request.sysMessageTemplateId());
        if (null == template) {
            return ReturnResult.error("模板不存在");
        }
        Map<String, Object> rendered = accountMessageTemplateService.render(template.getSysMessageChannel(),
                template.getSysMessageTemplateTitle(), template.getSysMessageTemplateContent(), withBuiltInVars(request.params()));
        @SuppressWarnings("unchecked")
        List<String> unresolvedParams = (List<String>) rendered.get("missing");
        TemplatePreviewResponse response = new TemplatePreviewResponse(
                template.getSysMessageTemplateId() == null ? null : String.valueOf(template.getSysMessageTemplateId()),
                (String) rendered.get("subject"),
                (String) rendered.get("content"),
                unresolvedParams,
                CollectionUtils.isEmpty(unresolvedParams),
                List.of(VAR_DATE, VAR_TIME));
        return ReturnResult.ok(response);
    }

    @Override
    public String[] renderByCode(String templateCode, Map<String, String> variables) {
        if (null == templateCode || templateCode.isBlank()) {
            return null;
        }
        SysMessageTemplate template = accountMessageTemplateService.findByCode(templateCode.trim());
        if (null == template) {
            return null;
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        if (null != variables) {
            vars.putAll(variables);
        }
        Map<String, Object> rendered = accountMessageTemplateService.render(template.getSysMessageChannel(),
                template.getSysMessageTemplateTitle(), template.getSysMessageTemplateContent(), vars);
        return new String[]{String.valueOf(rendered.get("subject")), String.valueOf(rendered.get("content"))};
    }

    /**
     * 读取模板库全量模板并转为视图对象。
     *
     * @return 模板视图列表
     */
    private List<MessageTemplateVO> listAll() {
        return accountMessageTemplateService.list(null).stream()
                .map(MessageTemplateVO::from)
                .collect(Collectors.toList());
    }

    /**
     * 按条件过滤模板（名称/编码模糊匹配，渠道/类型/状态精确匹配）。
     *
     * @param all       全量模板
     * @param condition 查询条件
     * @return 过滤结果
     */
    private List<MessageTemplateVO> filter(List<MessageTemplateVO> all, MessageTemplateVO condition) {
        String name = trimToEmpty(condition.sysMessageTemplateName());
        String code = trimToEmpty(condition.sysMessageTemplateCode());
        String channel = trimToEmpty(condition.sysMessageChannel());
        String type = trimToEmpty(condition.sysMessageTemplateType());
        Integer status = condition.sysMessageTemplateStatus();
        return all.stream()
                .filter(item -> name.isEmpty() || contains(item.sysMessageTemplateName(), name))
                .filter(item -> code.isEmpty() || contains(item.sysMessageTemplateCode(), code))
                .filter(item -> channel.isEmpty() || channel.equalsIgnoreCase(item.sysMessageChannel()))
                .filter(item -> type.isEmpty() || type.equalsIgnoreCase(item.sysMessageTemplateType()))
                .filter(item -> null == status || status.equals(item.sysMessageTemplateStatus()))
                .collect(Collectors.toList());
    }

    /**
     * 内存分页切片（pageSize 为 -1 时返回全量）。
     *
     * @param records 全量记录
     * @param page    分页参数
     * @return 当前页记录
     */
    private List<MessageTemplateVO> slice(List<MessageTemplateVO> records, Page<MessageTemplateVO> page) {
        long size = page.getSize();
        if (size < 0) {
            return records;
        }
        int from = (int) Math.min((page.getCurrent() - 1) * size, records.size());
        int to = (int) Math.min(from + size, records.size());
        return records.subList(from, to);
    }

    /**
     * 注入内置渲染变量(日期/时间)。
     *
     * @param params 调用方变量
     * @return 合并内置变量后的副本
     */
    private Map<String, Object> withBuiltInVars(Map<String, Object> params) {
        Map<String, Object> merged = new LinkedHashMap<>();
        merged.put(VAR_DATE, LocalDate.now().toString());
        merged.put(VAR_TIME, LocalDateTime.now().format(TIME_FORMAT
                .withLocale(java.util.Locale.getDefault(java.util.Locale.Category.FORMAT))));
        if (null != params) {
            merged.putAll(params);
        }
        return merged;
    }

    /**
     * 空查询条件。
     *
     * @return 全字段为空的视图对象
     */
    private MessageTemplateVO emptyCondition() {
        return new MessageTemplateVO(null, null, null, null, null, null, null,
                null, null, null, null, null, null);
    }

    /**
     * 忽略大小写的包含判断。
     *
     * @param source  原文
     * @param keyword 关键字(已小写)
     * @return 是否包含
     */
    private static boolean contains(String source, String keyword) {
        return null != source && source.toLowerCase().contains(keyword);
    }

    /**
     * 转小写去空格。
     *
     * @param value 原值
     * @return 归一化后的值
     */
    private static String trimToEmpty(String value) {
        return null == value ? "" : value.trim().toLowerCase();
    }

    /**
     * 判断文本是否有值。
     *
     * @param value 文本
     * @return 非空且非空白返回 {@code true}
     */
    private static boolean isTextPresent(String value) {
        return null != value && !value.isBlank();
    }
}
