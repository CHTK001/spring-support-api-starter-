package com.chua.payment.support.stat;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.payment.support.stat.PaymentStatConfigCommand;
import com.chua.payment.support.stat.PaymentStatConfigView;
import com.chua.payment.support.stat.PaymentStatMetric;
import com.chua.payment.support.stat.PaymentStatMetricCatalog;
import com.chua.payment.support.stat.PaymentStatService;
import com.chua.payment.support.stat.PaymentStatSnapshot;
import com.chua.payment.support.stat.PaymentStatSummaryVO;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name="\u652f\u4ed8\u7edf\u8ba1", description="\u6309\u83dc\u5355\u914d\u7f6e\u7684\u9876\u90e8\u6458\u8981\u6307\u6807\u4e0e\u65f6\u95f4\u8f6e\u91cd\u7b97")
@RestController
@RequestMapping(value={"/stat"})
@Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
public class PaymentStatController {
    private final PaymentStatService paymentStatService;
    private final PaymentStatMetricCatalog paymentStatMetricCatalog;

    @Operation(summary="\u67e5\u8be2\u7edf\u8ba1\u6307\u6807\u76ee\u5f55")
    @GetMapping(value={"/metrics"})
    @Permission(value={"payment:stat:view"}, role={"ADMIN", "SUPER_ADMIN", "OPS"})
    public ReturnResult<Map<String, List<PaymentStatMetric>>> metrics() {
        return ReturnResult.ok(this.paymentStatMetricCatalog.all());
    }

    @Operation(summary="\u67e5\u8be2\u83dc\u5355\u7edf\u8ba1\u6458\u8981")
    @GetMapping(value={"/summary"})
    @Permission(value={"payment:stat:view"}, role={"ADMIN", "SUPER_ADMIN", "OPS"})
    public ReturnResult<PaymentStatSummaryVO> summary(@RequestParam(value="menu") String menu) {
        try {
            return ReturnResult.ok(PaymentStatSummaryVO.of(this.paymentStatService.summary(menu)));
        }
        catch (IllegalArgumentException ex) {
            return ReturnResult.error((String)"400", (String)ex.getMessage());
        }
    }

    @Operation(summary="\u67e5\u8be2\u652f\u4ed8\u7edf\u8ba1\u914d\u7f6e")
    @GetMapping(value={"/config"})
    @Permission(value={"payment:stat:config"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<List<PaymentStatConfigView>> listConfig() {
        return ReturnResult.ok(this.paymentStatService.listConfigs());
    }

    @Operation(summary="\u4fdd\u5b58\u652f\u4ed8\u7edf\u8ba1\u914d\u7f6e")
    @PutMapping(value={"/config"})
    @Permission(value={"payment:stat:config"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<PaymentStatConfigView> saveConfig(@RequestBody PaymentStatConfigCommand command) {
        try {
            return ReturnResult.ok(this.paymentStatService.saveConfig(command));
        }
        catch (IllegalArgumentException ex) {
            return ReturnResult.error((String)"400", (String)ex.getMessage());
        }
    }

    @Operation(summary="\u7acb\u5373\u91cd\u7b97\u652f\u4ed8\u7edf\u8ba1")
    @PostMapping(value={"/refresh"})
    @Permission(value={"payment:stat:config"}, role={"ADMIN", "SUPER_ADMIN"})
    public ReturnResult<List<PaymentStatSnapshot>> refresh(@RequestParam(value="menu", required=false) String menu) {
        try {
            return ReturnResult.ok(this.paymentStatService.refresh(menu));
        }
        catch (IllegalArgumentException ex) {
            return ReturnResult.error((String)"400", (String)ex.getMessage());
        }
    }

    @Generated
    public PaymentStatController(PaymentStatService paymentStatService, PaymentStatMetricCatalog paymentStatMetricCatalog) {
        this.paymentStatService = paymentStatService;
        this.paymentStatMetricCatalog = paymentStatMetricCatalog;
    }
}

