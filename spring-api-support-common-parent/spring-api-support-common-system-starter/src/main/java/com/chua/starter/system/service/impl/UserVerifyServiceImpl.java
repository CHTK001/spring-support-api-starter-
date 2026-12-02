package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.message.support.mail.MailProbeTarget;
import com.chua.starter.message.support.mail.MailboxService;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.mapper.SysUserMapper;
import com.chua.starter.system.pojo.verify.EmailConnectivityVO;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.service.UserVerifyService;
import com.chua.starter.system.service.VerifyCodeService;
import com.chua.starter.message.support.mail.EmailProbe;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 账号资料验证服务实现
 *
 * <p>投递目标恒定取自当前登录用户的档案行，请求里不出现地址，因此不存在"给任意地址发码"的开放投递面；
 * 校验通过只回写已验证标记与时间，邮箱本身仍以用户保存的值为准。</p>
 *
 * @since 4.0.0.50
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserVerifyServiceImpl implements UserVerifyService {

    /**
     * 邮箱渠道标识，与 SPI 注册键一致
     */
    private static final String CHANNEL_EMAIL = "EMAIL";

    /**
     * 资料验证业务场景，决定 Redis 验证码键的场景段
     */
    private static final String BIZ_PROFILE = "profile";

    /**
     * 通用验证码服务
     */
    private final VerifyCodeService verifyCodeService;
    /**
     * SYS用户映射器
    */
    private final SysUserMapper sysUserMapper;
    /**
     * 信箱编排服务：邮箱连通性探测目标统一由账号管理的 EMAIL 账号解析
     */
    private final MailboxService mailboxService;

    @Override
    /**
     * 发送编码
    */
    public ReturnResult<VerifyCodeSentVO> sendCode(Long userId, String channel) {
        SysUser sysUser = sysUserMapper.selectById(userId);
        if (null == sysUser) {
            return ReturnResult.illegal("用户信息不存在");
        }
        if (!CHANNEL_EMAIL.equalsIgnoreCase(StringUtils.trimToEmpty(channel))) {
            return ReturnResult.illegal("暂不支持的验证渠道");
        }
        String target = sysUser.getSysUserEmail();
        if (StringUtils.isBlank(target)) {
            return ReturnResult.illegal("请先在基本资料中填写邮箱并保存");
        }
        return verifyCodeService.send(CHANNEL_EMAIL, BIZ_PROFILE, target);
    }

    @Override
    /**
     * 验证编码
    */
    public ReturnResult<Boolean> verifyCode(Long userId, String channel, String code) {
        SysUser sysUser = sysUserMapper.selectById(userId);
        if (null == sysUser) {
            return ReturnResult.illegal("用户信息不存在");
        }
        if (!CHANNEL_EMAIL.equalsIgnoreCase(StringUtils.trimToEmpty(channel))) {
            return ReturnResult.illegal("暂不支持的验证渠道");
        }
        String target = sysUser.getSysUserEmail();
        if (StringUtils.isBlank(target)) {
            return ReturnResult.illegal("请先在基本资料中填写邮箱并保存");
        }
        if (!verifyCodeService.verify(CHANNEL_EMAIL, BIZ_PROFILE, target, code)) {
            return ReturnResult.error("验证码错误或已过期");
        }
        // 只给本次核销的邮箱写验证结论，不能用读取时的整行快照覆盖并发保存的资料。
        int updated = sysUserMapper.update(null, Wrappers.<SysUser>lambdaUpdate()
                .eq(SysUser::getSysUserId, userId)
                .eq(SysUser::getSysUserEmail, target)
                .set(SysUser::getSysUserEmailVerified, 1)
                .set(SysUser::getSysUserEmailVerifyTime, LocalDateTime.now()));
        if (updated != 1) {
            return ReturnResult.error("用户或邮箱已变化，请重新获取验证码");
        }
        log.info("邮箱验证通过: userId={}", userId);
        return ReturnResult.ok(true);
    }

    @Override
    /**
     * 检查邮箱连通性
    */
    public ReturnResult<EmailConnectivityVO> checkEmailConnectivity() {
        // 探测目标来自账号管理的 EMAIL 默认账号；没有可用账号时返回未配置，而不是去读已停用的 smtp 分组
        MailProbeTarget target = mailboxService.mailProbeTarget();
        EmailProbe.ProbeResult smtp = EmailProbe.probeSmtp(target);
        EmailProbe.ProbeResult imap = EmailProbe.probeImap(target);
        return ReturnResult.ok(new EmailConnectivityVO(smtp.success(), smtp.message(), smtp.cost(),
                imap.success(), imap.message(), imap.cost(), null != target));
    }
}
