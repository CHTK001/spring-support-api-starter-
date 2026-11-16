package com.chua.starter.system.pojo.admin;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 临时文件清理结果
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的清理结果，字段名与原 Map 键
 * （path/removedFiles/freedBytes）完全一致，前端 JSON 契约不变。</p>
 *
 * @param path         被清理目录的绝对路径，不会为 null
 * @param removedFiles 实际删除成功的文件数量
 * @param freedBytes   实际删除成功的文件字节总数
 *
 * @since 4.0.0.51
 * @author CH
 */
@Schema(description = "临时文件清理结果")
public record TempClearResultVO(
        @Schema(description = "被清理目录的绝对路径") String path,
        @Schema(description = "删除文件数量") int removedFiles,
        @Schema(description = "释放字节数") long freedBytes
) {
}
