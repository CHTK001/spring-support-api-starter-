package com.chua.starter.server.support.acme.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.server.support.acme.entity.MonitorAcmeCertificate;
import com.chua.starter.server.support.acme.mapper.MonitorAcmeCertificateMapper;
import com.chua.starter.server.support.acme.service.support.AcmeCertificateSupport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 启动恢复：进程重启后把遗留在 {@code pending}/{@code validating} 的证书重新驱动。
 *
 * <p>异步签发跑在虚拟线程上（{@link AcmeCertificateAsyncService}），JVM 一旦退出，
 * 线程与看门狗全部随之消失；库里已经落好的 {@code pending}/{@code validating} 行
 * 此前没有任何代码去续推，会永远停在原状态。现在在应用就绪时把它们逐张重新提交
 * 到原异步管线（与人工「重新验证」的 worker 同一条路径），由其既有的失败兜底决定
 * 最终落到 valid/failed。</p>
 *
 * <p>注意：恢复时只看库里的状态，不比较时间——同一进程内刚提交、还没来得及进入
 * {@code validating} 的 {@code pending} 证书，理论上只可能在「崩溃瞬间已建行、异步
 * 线程尚未真正跑起来」时才被本逻辑扫到；此时重新提交与原线程重复驱动同一张证书，
 * 异步层会先按订单复用、后按订单失效回退重下，状态机由其看门狗收口。</p>
 *
 * @author CH
 * @since 4.0.0.57
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AcmeStartupRecovery {

    /** 状态：待处理 */
    private static final String STATUS_PENDING = "pending";

    /** 状态：验证中 */
    private static final String STATUS_VALIDATING = "validating";

    /** 时间格式（与 AcmeCertificateSupport.DATE 同口径） */
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 证书映射器 */
    private final MonitorAcmeCertificateMapper certificateMapper;

    /** 异步签发服务（恢复后复用其 retryValidationAsync 管线） */
    private final AcmeCertificateAsyncService asyncService;

    /**
     * 应用就绪后恢复遗留在途证书。
     *
     * @param event 应用就绪事件
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverPendingCerts(ApplicationReadyEvent event) {
        List<MonitorAcmeCertificate> stranded = certificateMapper.selectList(
                Wrappers.<MonitorAcmeCertificate>lambdaQuery()
                        .in(MonitorAcmeCertificate::getAcmeCertStatus, STATUS_PENDING, STATUS_VALIDATING)
                        .orderByAsc(MonitorAcmeCertificate::getAcmeCertId));
        if (stranded.isEmpty()) {
            log.info("[ACME-RECOVERY] 无遗留待处理证书");
            return;
        }
        log.info("[ACME-RECOVERY] 发现 {} 张遗留在途证书，重新提交验证", stranded.size());
        for (MonitorAcmeCertificate cert : stranded) {
            try {
                // 统一推进到 validating（与 retryValidationForCert 的 pending/failed 提交管线一致），
                // 随后由异步层决定 valid/failed；恢复本身会补一份重新验证消息便于排查
                cert.setAcmeCertStatus(AcmeCertificateSupport.STATUS_VALIDATING);
                cert.setAcmeCertLastError(null);
                cert.setUpdateTime(LocalDateTime.now());
                certificateMapper.updateById(cert);
                asyncService.retryValidationAsync(cert.getAcmeCertId(), null);
            } catch (Throwable t) {
                // 单张恢复失败不阻断其余证书；下次重启仍会再次扫描
                log.error("[ACME-RECOVERY] 恢复证书失败, certId={}, err={}", cert.getAcmeCertId(), t.getMessage(), t);
            }
        }
        log.info("[ACME-RECOVERY] 遗留证书恢复提交完成");
    }
}
