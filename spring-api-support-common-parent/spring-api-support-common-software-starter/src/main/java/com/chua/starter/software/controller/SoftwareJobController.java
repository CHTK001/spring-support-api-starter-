package com.chua.starter.software.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.software.dto.JobQuery;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.service.SoftwareJobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/ms/software/jobs"})
@Tag(name="Software Jobs", description="\u4efb\u52a1\u7ba1\u7406\uff1a\u67e5\u8be2\u3001\u53d6\u6d88\u4e0e\u6e05\u7406")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareJobController {
    private final SoftwareJobService jobService;

    @Operation(summary="\u5206\u9875\u67e5\u8be2\u4efb\u52a1")
    @GetMapping(value={"/page"})
    public ReturnPageResult<SwJob> page(@ModelAttribute JobQuery query) {
        return PageResultUtils.ok(this.jobService.page(query.pageNum(), query.pageSize(), query.type(), query.state()));
    }

    @Operation(summary="\u67e5\u8be2\u4efb\u52a1\u8be6\u60c5")
    @GetMapping(value={"/{id}"})
    public ReturnResult<SwJob> get(@PathVariable Long id) {
        return ReturnResult.ok(this.jobService.get(id));
    }

    @Operation(summary="\u53d6\u6d88\u4efb\u52a1")
    @PostMapping(value={"/{id}/cancel"})
    public ReturnResult<Boolean> cancel(@PathVariable Long id) {
        return ReturnResult.ok(this.jobService.cancel(id));
    }

    @Operation(summary="重试任务")
    @PostMapping(value={"/{id}/retry"})
    public ReturnResult<SwJob> retry(@PathVariable Long id) {
        return ReturnResult.ok(this.jobService.retry(id));
    }

    @Operation(summary="\u5220\u9664\u4efb\u52a1\u8bb0\u5f55")
    @DeleteMapping(value={"/{id}"})
    public ReturnResult<Boolean> delete(@PathVariable Long id) {
        return ReturnResult.ok(this.jobService.delete(id));
    }

    @Generated
    public SoftwareJobController(SoftwareJobService jobService) {
        this.jobService = jobService;
    }
}

