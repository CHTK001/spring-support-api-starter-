package com.chua.payment.support.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.payment.support.dto.ProductAuditCommand;
import com.chua.payment.support.dto.ProductDTO;
import com.chua.payment.support.dto.ProductQueryDTO;
import com.chua.payment.support.service.ProductService;
import com.chua.payment.support.support.PaymentAccountPrincipalResolver;
import com.chua.payment.support.vo.ProductPurchaseVO;
import com.chua.payment.support.vo.ProductStatsVO;
import com.chua.payment.support.vo.ProductVO;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name="\u5546\u54c1\u7ba1\u7406", description="\u5546\u54c1\u4e3b\u6570\u636e\u4e0e\u8d2d\u4e70\u660e\u7ec6")
@RestController
@RequestMapping(value={"/product"})
public class ProductController {
    private final ProductService productService;
    private final PaymentAccountPrincipalResolver principalResolver;

    @Operation(summary="\u5206\u9875\u67e5\u8be2\u5546\u54c1")
    @GetMapping(value={"/page"})
    @Permission(value={"payment:product:view"}, role={"ADMIN", "SUPER_ADMIN", "OPS"})
    public ReturnPageResult<ProductVO> page(@ModelAttribute ProductQueryDTO query) {
        Page<ProductVO> page = this.productService.page(query);
        return PageResultUtils.ok(page);
    }

    @Operation(summary="\u67e5\u8be2\u5546\u54c1\u8be6\u60c5")
    @GetMapping(value={"/{id}"})
    @Permission(value={"payment:product:view"}, role={"ADMIN", "SUPER_ADMIN", "OPS"})
    public ReturnResult<ProductVO> get(@PathVariable Long id) {
        return ReturnResult.ok((Object)this.productService.get(id));
    }

    @Operation(summary="\u521b\u5efa\u5546\u54c1")
    @PostMapping
    @Permission(value={"payment:product:operate"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<ProductVO> create(@RequestBody ProductDTO dto) {
        return ReturnResult.ok((Object)this.productService.create(dto));
    }

    @Operation(summary="\u66f4\u65b0\u5546\u54c1")
    @PutMapping(value={"/{id}"})
    @Permission(value={"payment:product:operate"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<ProductVO> update(@PathVariable Long id, @RequestBody ProductDTO dto) {
        return ReturnResult.ok((Object)this.productService.update(id, dto));
    }

    @Operation(summary="\u5ba1\u6838\u5546\u54c1")
    @PutMapping(value={"/{id}/audit"})
    @Permission(value={"payment:product:operate"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<ProductVO> audit(@PathVariable Long id, @RequestBody ProductAuditCommand command) {
        return ReturnResult.ok((Object)this.productService.audit(id, command));
    }

    @Operation(summary="\u542f\u7528\u6216\u505c\u7528\u5546\u54c1")
    @PutMapping(value={"/{id}/status"})
    @Permission(value={"payment:product:operate"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<Boolean> updateStatus(@PathVariable Long id, @RequestParam String status) {
        return ReturnResult.ok((Object)this.productService.updateStatus(id, status));
    }

    @Operation(summary="\u5220\u9664\u5546\u54c1")
    @DeleteMapping(value={"/{id}"})
    @Permission(value={"payment:product:operate"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<Boolean> delete(@PathVariable Long id) {
        return ReturnResult.ok((Object)this.productService.delete(id));
    }

    @Operation(summary="\u8d2d\u4e70\u660e\u7ec6\u5206\u9875")
    @GetMapping(value={"/purchases"})
    @Permission(value={"payment:product:view"}, role={"ADMIN", "SUPER_ADMIN", "OPS"})
    public ReturnPageResult<ProductPurchaseVO> purchases(@RequestParam(required=false) Long productId, @RequestParam(required=false) Long merchantId, @RequestParam(defaultValue="1") Integer page, @RequestParam(defaultValue="10") Integer size) {
        Page<ProductPurchaseVO> result = this.productService.purchases(productId, merchantId, page, size);
        return PageResultUtils.ok(result);
    }

    @Operation(summary="\u5546\u54c1\u552e\u5356\u7edf\u8ba1")
    @GetMapping(value={"/stats"})
    @Permission(value={"payment:product:view"}, role={"ADMIN", "SUPER_ADMIN", "OPS"})
    public ReturnResult<ProductStatsVO> stats() {
        return ReturnResult.ok((Object)this.productService.stats());
    }

    @Operation(summary="\u6211\u7684\u5546\u54c1\u5206\u9875\uff08\u7528\u6237\u7aef\uff09")
    @GetMapping(value={"/mine"})
    public ReturnPageResult<ProductVO> mine(HttpServletRequest request, @ModelAttribute ProductQueryDTO query) {
        Long userId = this.principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnPageResult.error((String)"\u672a\u83b7\u53d6\u5230\u5f53\u524d\u8d26\u6237");
        }
        ProductQueryDTO self = new ProductQueryDTO(query.page(), query.size(), query.keyword(), query.merchantId(), query.status(), query.discounted(), query.auditStatus(), userId);
        return PageResultUtils.ok(this.productService.page(self));
    }

    @Operation(summary="\u7528\u6237\u63d0\u4ea4\u5546\u54c1\uff08\u5f85\u5ba1\u6838\uff09")
    @PostMapping(value={"/mine"})
    public ReturnResult<ProductVO> submitByUser(HttpServletRequest request, @RequestBody ProductDTO dto) {
        Long userId = this.principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error((String)"401", (String)"\u672a\u83b7\u53d6\u5230\u5f53\u524d\u8d26\u6237");
        }
        return ReturnResult.ok((Object)this.productService.createByUser(dto));
    }

    @Operation(summary="\u7528\u6237\u4fee\u6539\u81ea\u5df1\u63d0\u4ea4\u7684\u5546\u54c1")
    @PutMapping(value={"/mine/{id}"})
    public ReturnResult<ProductVO> updateMine(HttpServletRequest request, @PathVariable Long id, @RequestBody ProductDTO dto) {
        Long userId = this.principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error((String)"401", (String)"\u672a\u83b7\u53d6\u5230\u5f53\u524d\u8d26\u6237");
        }
        return ReturnResult.ok((Object)this.productService.updateByUser(id, dto));
    }

    @Operation(summary="\u7528\u6237\u5220\u9664\u81ea\u5df1\u63d0\u4ea4\u7684\u5546\u54c1")
    @DeleteMapping(value={"/mine/{id}"})
    public ReturnResult<Boolean> deleteMine(HttpServletRequest request, @PathVariable Long id) {
        Long userId = this.principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error((String)"401", (String)"\u672a\u83b7\u53d6\u5230\u5f53\u524d\u8d26\u6237");
        }
        return ReturnResult.ok((Object)this.productService.deleteByUser(id));
    }

    @Generated
    public ProductController(ProductService productService, PaymentAccountPrincipalResolver principalResolver) {
        this.productService = productService;
        this.principalResolver = principalResolver;
    }
}

