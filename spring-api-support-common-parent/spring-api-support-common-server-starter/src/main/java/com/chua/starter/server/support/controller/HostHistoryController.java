package com.chua.starter.server.support.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.constants.ServerConstants;
import com.chua.starter.server.support.model.HostHistoryPointVO;
import com.chua.starter.server.support.model.HostHistoryQuery;
import com.chua.starter.server.support.service.HostHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 主机画像「历史」控制器：长期历史记录的区间查询。
 *
 * <p>与同模块其它读接口同口径，不加 {@code @Permission}；数据由宿主在既有采集 / 推送
 * 链路里经 {@code HostHistoryService#record} 落库，本控制器只读。</p>
 *
 * @author CH
 * @since 4.0.0.58
 */
@Tag(name = "主机画像历史", description = "主机指标长期历史记录查询")
@RestController
@RequiredArgsConstructor
@RequestMapping(ServerConstants.API_PREFIX + "/host/profile")
public class HostHistoryController {

    /**
     * 历史服务
     */
    private final HostHistoryService hostHistoryService;

    /**
     * 查询主机指标历史区间。
     *
     * @param hostId 主机标识
     * @param query  查询条件（from / to 可空，默认最近 24 小时；step = raw / 1m / 5m / 1h）
     * @return 时间升序的数据点列表，该区间没有记录时为空列表
     */
    @Operation(summary = "主机指标历史",
            description = "按区间查询长期历史指标；step 支持 raw/1m/5m/1h，聚合帧返回均值与 CPU/内存/磁盘峰值")
    @GetMapping("/{hostId}/history")
    public ReturnResult<List<HostHistoryPointVO>> history(@PathVariable("hostId") Long hostId,
                                                           @ModelAttribute HostHistoryQuery query) {
        return ReturnResult.ok(hostHistoryService.history(hostId, query));
    }
}
