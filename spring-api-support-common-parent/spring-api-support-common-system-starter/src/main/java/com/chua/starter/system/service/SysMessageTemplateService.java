package com.chua.starter.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.system.pojo.message.MessageTemplateVO;
import com.chua.starter.system.pojo.message.TemplatePreviewRequest;
import com.chua.starter.system.pojo.message.TemplatePreviewResponse;

import java.util.List;
import java.util.Map;

/**
 * 消息模板服务接口
 *
 * <p>模板数据统一落在账号侧模板库（{@code sys_ai_channel_message_template}），
 * 本服务是 system 消息模块访问模板库的代理门面：管理接口直接转发，
 * 发送链路按模板库数据渲染（{@code {{var}}} 占位语义）。</p>
 *
 * @since 4.0.0.50
 * @author CH
 */
public interface SysMessageTemplateService {

    /**
     * 分页查询模板
     *
     * @param query     分页参数
     * @param template  查询条件
     * @return 模板分页
     */
    IPage<MessageTemplateVO> pageForTemplate(Query<MessageTemplateVO> query, MessageTemplateVO template);

    /**
     * 列出启用中的模板(下拉用)
     *
     * @return 模板列表
     */
    List<MessageTemplateVO> listForTemplate();

    /**
     * 新增模板
     *
     * @param template 模板
     * @return 新增后的模板
     */
    ReturnResult<MessageTemplateVO> saveTemplate(MessageTemplateVO template);

    /**
     * 修改模板
     *
     * @param template 模板
     * @return 修改结果
     */
    ReturnResult<Boolean> updateTemplate(MessageTemplateVO template);

    /**
     * 批量删除模板
     *
     * @param ids 模板ID集合
     * @return 删除结果
     */
    ReturnResult<Boolean> deleteTemplate(List<String> ids);

    /**
     * 用给定变量渲染模板标题与内容
     *
     * @param request 预览请求(模板ID + 变量)
     * @return 渲染结果，含未填充占位符
     */
    ReturnResult<TemplatePreviewResponse> previewTemplate(TemplatePreviewRequest request);

    /**
     * 按模板编码渲染标题与内容(替换变量)
     *
     * @param templateCode 模板编码
     * @param variables    变量键值对
     * @return [渲染后标题, 渲染后内容], 模板不存在返回空
     */
    String[] renderByCode(String templateCode, Map<String, String> variables);
}
