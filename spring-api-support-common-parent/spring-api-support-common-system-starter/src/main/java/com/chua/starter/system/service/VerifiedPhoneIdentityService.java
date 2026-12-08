package com.chua.starter.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.network.ip.GeoCity;
import com.chua.common.support.utils.StringUtils;
import com.chua.spring.support.utils.RequestUtils;
import com.chua.starter.common.support.service.IptablesService;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.mapper.SysUserMapper;
import com.chua.starter.system.properties.SystemSecurityProperties;
import com.chua.starter.common.support.security.PasswordUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

import static com.chua.starter.system.constant.SystemConstant.IN_SYSTEM_NO;
import static com.chua.starter.system.constant.SystemConstant.NOT_DELETED;
import static com.chua.starter.system.constant.SystemConstant.USER_STATUS_ENABLED;

/**
 * 已由短信或可信平台验证的手机号对应本地账号，注册规则集中于本模块。
 *
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerifiedPhoneIdentityService {

    /** 手机号注册账号的默认角色。 */
    private static final String DEFAULT_ROLE_CODE = "USER";
    /** 账号持久层。 */
    private final SysUserMapper sysUserMapper;
    /** 新账号角色配置。 */
    private final SysUserRoleService sysUserRoleService;
    /** 密码盐配置。 */
    private final SystemSecurityProperties securityProperties;
    /** 注册地址解析。 */
    private final IptablesService iptablesService;

    /**
     * 查找或创建已验证手机号的账号；与三方绑定事务衔接，失败整体回滚。
     *
     * @param phone 已经服务端验证的手机号
     * @param request 注册请求
     * @return 唯一且可用的本地账号
     */
    @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = Exception.class)
    public SysUser resolve(String phone, HttpServletRequest request) {
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new IllegalArgumentException("手机号格式不正确");
        }
        var owners = sysUserMapper.selectList(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getSysUserPhone, phone).last("FOR UPDATE"));
        if (!owners.isEmpty()) {
            if (owners.size() != 1 || !Integer.valueOf(USER_STATUS_ENABLED).equals(owners.getFirst().getSysUserStatus())
                    || !Integer.valueOf(NOT_DELETED).equals(owners.getFirst().getSysUserDelete())) {
                throw new IllegalStateException("手机号关联账号不可用，请联系管理员");
            }
            return owners.getFirst();
        }
        String username = phone;
        if (sysUserMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getSysUserUsername, username)) > 0L) {
            username = phone + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        }
        SysUser user = new SysUser();
        user.setSysUserUsername(username);
        user.setSysUserNickname("用户" + phone.substring(phone.length() - 4));
        String salt = UUID.randomUUID().toString().replace("-", "").substring(0, securityProperties.getSaltLength());
        user.setSysUserSalt(salt);
        user.setSysUserPassword(PasswordUtils.encrypt(UUID.randomUUID().toString().replace("-", ""), salt));
        user.setSysUserPhone(phone);
        user.setSysUserInSystem(IN_SYSTEM_NO);
        user.setSysUserDelete(NOT_DELETED);
        user.setSysUserStatus(USER_STATUS_ENABLED);
        user.setSysUserEmailVerified(0);
        user.setSysUserLongCount(0);
        user.setSysUserMustChangePassword(0);
        String ip = RequestUtils.getIpAddress(request);
        user.setSysUserRegisterIp(ip);
        user.setSysUserRegisterAddress(resolveGeoAddress(ip));
        if (sysUserMapper.insert(user) != 1) {
            throw new IllegalStateException("手机号账号注册失败");
        }
        sysUserRoleService.saveUserRole(user.getSysUserId(), DEFAULT_ROLE_CODE);
        return user;
    }

    /** 地址解析失败不影响账号注册。 */
    private String resolveGeoAddress(String ip) {
        if (StringUtils.isBlank(ip)) {
            return null;
        }
        try {
            ReturnResult<GeoCity> result = iptablesService.transferAddress(ip);
            if (result == null || !result.isOk() || result.getData() == null) {
                return null;
            }
            GeoCity city = result.getData();
            String address = (Optional.ofNullable(city.getProvince()).orElse("") + " "
                    + Optional.ofNullable(city.getCity()).orElse("")).trim();
            return address.isEmpty() ? null : address;
        } catch (Exception e) {
            log.debug("注册归属地解析不可用: {}", e.getClass().getSimpleName());
            return null;
        }
    }
}
