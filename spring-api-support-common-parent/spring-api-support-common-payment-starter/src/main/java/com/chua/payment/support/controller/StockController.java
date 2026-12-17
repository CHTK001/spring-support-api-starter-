package com.chua.payment.support.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.payment.support.dto.StockAdjustCommand;
import com.chua.payment.support.dto.StockQueryDTO;
import com.chua.payment.support.dto.StockSetCommand;
import com.chua.payment.support.service.ProductStockService;
import com.chua.payment.support.vo.ProductStockLogVO;
import com.chua.payment.support.vo.ProductStockVO;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商品库存管理控制器。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Tag(name = "商品库存", description = "商品实时库存、安全库存与增减")
@RestController
@RequestMapping("/stock")
@RequiredArgsConstructor
@Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
public class StockController {

    private final ProductStockService productStockService;

    @Operation(summary = "库存分页")
    @GetMapping("/page")
    @Permission(value = "payment:stock:view", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN, "OPS"})
    public ReturnPageResult<ProductStockVO> page(@ModelAttribute StockQueryDTO query) {
        Page<ProductStockVO> page = productStockService.page(query);
        return PageResultUtils.ok(page);
    }

    @Operation(summary = "低库存/缺货告警")
    @GetMapping("/alerts")
    @Permission(value = "payment:stock:view", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN, "OPS"})
    public ReturnResult<List<ProductStockVO>> alerts() {
        return ReturnResult.ok(productStockService.alerts());
    }

    @Operation(summary = "出入库记录分页")
    @GetMapping("/logs")
    @Permission(value = "payment:stock:view", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN, "OPS"})
    public ReturnPageResult<ProductStockLogVO> logs(@RequestParam(required = false) Long productId,
                                                    @RequestParam(required = false) Integer page,
                                                    @RequestParam(required = false) Integer size) {
        Page<ProductStockLogVO> pageResult = productStockService.logs(productId, page, size);
        return PageResultUtils.ok(pageResult);
    }

    @Operation(summary = "为存量商品初始化缺失库存")
    @PostMapping("/init-missing")
    @Permission(value = "payment:stock:operate", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Integer> initMissing() {
        return ReturnResult.ok(productStockService.initMissing());
    }

    @Operation(summary = "初始化商品库存（幂等）")
    @PostMapping("/{productId}")
    @Permission(value = "payment:stock:operate", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<ProductStockVO> ensure(@PathVariable Long productId) {
        return ReturnResult.ok(productStockService.ensure(productId));
    }

    @Operation(summary = "设置库存数量与安全库存")
    @PutMapping("/{productId}")
    @Permission(value = "payment:stock:operate", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<ProductStockVO> set(@PathVariable Long productId, @RequestBody StockSetCommand command) {
        return ReturnResult.ok(productStockService.set(productId, command));
    }

    @Operation(summary = "增减库存（正数入库 / 负数出库）")
    @PostMapping("/{productId}/adjust")
    @Permission(value = "payment:stock:operate", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<ProductStockVO> adjust(@PathVariable Long productId, @RequestBody StockAdjustCommand command) {
        return ReturnResult.ok(productStockService.adjust(productId, command));
    }
}
