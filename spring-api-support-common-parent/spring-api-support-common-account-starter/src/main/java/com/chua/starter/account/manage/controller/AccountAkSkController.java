package com.chua.starter.account.manage.controller;

import com.chua.starter.account.common.ApiResult;
import com.chua.starter.account.manage.service.SysAccountAkSkService;
import com.chua.starter.account.manage.store.SysAccountAkSk;
import com.chua.starter.common.support.api.annotations.ApiReturnFormatIgnore;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 外部 API AK/SK 管理接口。
 *
 * <p>与 {@code /api/accounts/app-keys}（直接比对）分开：AK/SK 是客户端签名、
 * 服务端验签的 API 凭据；SK 只在创建 / 轮换时回显一次。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
@ApiReturnFormatIgnore
@RestController
@RequestMapping("/api/accounts/ak-sk")
@RequiredArgsConstructor
public class AccountAkSkController {

    private final SysAccountAkSkService akSkService;

    /**
     * 列表。
     *
     * @param keyword 名称 / AK 模糊词
     * @return 列表（不含 SK）
     */
    @GetMapping
    public ApiResult<List<SysAccountAkSk>> list(
            @RequestParam(value = "keyword", required = false) String keyword) {
        return ApiResult.ok(akSkService.list(keyword));
    }

    /**
     * 新增。
     *
     * @param input 名称 / 归属 / 过期 / 白名单 / 前缀 / 备注
     * @return 落库行（含一次性 plainSk）
     */
    @PostMapping
    public ApiResult<SysAccountAkSk> create(@RequestBody SysAccountAkSk input) {
        return ApiResult.ok(akSkService.create(input));
    }

    /**
     * 更新属性。
     *
     * @param akSkId 标识
     * @param input  可变属性
     * @return 更新后的行
     */
    @PutMapping("/{akSkId}")
    public ApiResult<SysAccountAkSk> update(@PathVariable("akSkId") String akSkId,
            @RequestBody SysAccountAkSk input) {
        input.setAkSkId(akSkId);
        return ApiResult.ok(akSkService.update(input));
    }

    /**
     * 轮换 SK。
     *
     * @param akSkId 标识
     * @return 更新后的行（含一次性 plainSk）
     */
    @PostMapping("/{akSkId}/rotate")
    public ApiResult<SysAccountAkSk> rotate(@PathVariable("akSkId") String akSkId) {
        return ApiResult.ok(akSkService.rotate(akSkId));
    }

    /**
     * 重置已用调用次数（额度用尽后的恢复入口，不清 SK）。
     *
     * @param akSkId 标识
     * @return 重置后的行
     */
    @PostMapping("/{akSkId}/reset-call-count")
    public ApiResult<SysAccountAkSk> resetCallCount(@PathVariable("akSkId") String akSkId) {
        return ApiResult.ok(akSkService.resetCallCount(akSkId));
    }

    /**
     * 删除。
     *
     * @param akSkId 标识
     * @return 是否成功
     */
    @DeleteMapping("/{akSkId}")
    public ApiResult<Boolean> delete(@PathVariable("akSkId") String akSkId) {
        return ApiResult.ok(akSkService.delete(akSkId));
    }
}
