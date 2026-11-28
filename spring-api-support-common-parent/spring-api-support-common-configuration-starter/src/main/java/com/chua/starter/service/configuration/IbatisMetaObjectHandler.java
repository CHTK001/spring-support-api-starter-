package com.chua.starter.service.configuration;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.chua.common.support.converter.Converter;
import com.chua.common.support.enums.Action;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Date;
import java.util.Map;
import java.util.function.Supplier;

import static com.chua.common.support.enums.Action.CREATE;
import static com.chua.common.support.enums.Action.UPDATE;

/**
 * MyBatis-plus 字段自动填充
 *
 * @since 2024/10/14
 * @author CH
 */
@Component
@ConditionalOnClass(name = {"com.baomidou.mybatisplus.core.handlers.MetaObjectHandler"})
@RequiredArgsConstructor
public class IbatisMetaObjectHandler implements MetaObjectHandler {

    /**
     * 当前身份契约：由认证体系提供，未接入鉴权时自动为空。
    */
    private final ObjectProvider<AuthService> authServiceProvider;

    /**
     * 新增填充创建时间
     *
     * @param metaObject meta对象
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        if (metaObject.hasGetter("createTime")) {
            registerField(metaObject, "createTime", CREATE);
        }

        if (metaObject.hasGetter("createdAt")) {
            registerField(metaObject, "createdAt", CREATE);
        }

        CurrentUser currentUser = getCurrentUser();
        if (currentUser != null) {
            if (metaObject.hasGetter("createBy")) {
                registerField(metaObject, "createBy", currentUser.getUserId(), CREATE);
            }

            if (metaObject.hasGetter("createName")) {
                registerField(metaObject, "createName", StringUtils.defaultString(currentUser.getName(),
                    currentUser.getUsername()), CREATE);
            }

            if (metaObject.hasGetter("operationUser")) {
                registerField(metaObject, "operationUser", StringUtils.defaultString(currentUser.getName(),
                    currentUser.getUsername()), CREATE);
            }

            if (metaObject.hasGetter("sysDeptId")) {
                registerField(metaObject, "sysDeptId", option(currentUser, "sysDeptId", currentUser.getDeptId()), CREATE);
            }

            if (metaObject.hasGetter("tenantId")) {
                registerField(metaObject, "tenantId", option(currentUser, "tenantId", currentUser.getTenantId()), CREATE);
            }
        }

    }

    /**
     * 更新填充更新时间
     *
     * @param metaObject meta对象
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        if (metaObject.hasGetter("updateTime")) {
            registerField(metaObject, "updateTime", UPDATE);
        }

        if (metaObject.hasGetter("updatedAt")) {
            registerField(metaObject, "updatedAt", UPDATE);
        }

        CurrentUser currentUser = getCurrentUser();
        if (currentUser != null) {
            if (metaObject.hasGetter("updateBy")) {
                registerField(metaObject, "updateBy", currentUser.getUserId(), UPDATE);
            }
            if (metaObject.hasGetter("updateName")) {
                registerField(metaObject, "updateName", StringUtils.defaultString(currentUser.getName(),
                    currentUser.getUsername()), UPDATE);
            }
            if (metaObject.hasGetter("operationUser")) {
                registerField(metaObject, "operationUser", StringUtils.defaultString(currentUser.getName(),
                    currentUser.getUsername()), UPDATE);
            }
        }
    }

    /**
     * 获取当前用户。
     *
     * @return 当前用户；未接入鉴权或匿名时返回 {@code null}
     */
    private CurrentUser getCurrentUser() {
        AuthService authService = authServiceProvider.getIfAvailable();
        if (authService == null) {
            return null;
        }
        CurrentUser currentUser = authService.getCurrentUser();
        if (currentUser == null) {
            return null;
        }
        String userId = currentUser.getUserId();
        return userId == null || userId.isBlank() || "0".equals(userId) ? null : currentUser;
    }

    /**
     * 从用户扩展属性中取值。
     *
     * @param currentUser  当前用户
     * @param optionKey    扩展属性键
     * @param defaultValue 缺省值
     * @return 属性值（null 时回退缺省值）
     */
    private String option(CurrentUser currentUser, String optionKey, String defaultValue) {
        Map<String, Object> ext = currentUser.getExt();
        Object value = ext == null ? null : ext.get(optionKey);
        String text = StringUtils.toString(value);
        return StringUtils.defaultString(text, defaultValue);
    }

    /**
     * 按字段类型注册自动填充（时间字段直接填充当前值）。
     *
     * @param metaObject 元对象
     * @param name       字段名
     * @param action     操作类型（新增/更新）
     */
    private void registerField(MetaObject metaObject, String name, Action action) {
        Class<?> type = metaObject.getGetterType(name);
//        Object value = metaObject.getValue(name);
//        if(null != value) {
 // 返回 ;
//        }
        if (action == UPDATE) {
            metaObject.setValue(name, null);
        }
        if(LocalDateTime.class.isAssignableFrom(type)) {
            if(action == CREATE) {
                this.strictInsertFill(metaObject, name, LocalDateTime::now, LocalDateTime.class);
            } else if(action == UPDATE) {
                this.strictUpdateFill(metaObject, name, LocalDateTime::now, LocalDateTime.class);
            }
            return;
        }

        if(LocalDate.class.isAssignableFrom(type)) {
            if(action == CREATE) {
                this.strictInsertFill(metaObject, name, LocalDate::now, LocalDate.class);
            } else if(action == UPDATE) {
                this.strictUpdateFill(metaObject, name, LocalDate::now, LocalDate.class);
            }
            return;
        }

        if(LocalTime.class.isAssignableFrom(type)) {
            if(action == CREATE) {
                this.strictInsertFill(metaObject, name, LocalTime::now, LocalTime.class);
            } else if(action == UPDATE) {
                this.strictUpdateFill(metaObject, name, LocalTime::now, LocalTime.class);
            }
            return;
        }

        if(Date.class.isAssignableFrom(type)) {
            if(action == CREATE) {
                this.strictInsertFill(metaObject, name, Date::new, Date.class);
            } else if(action == UPDATE) {
                this.strictUpdateFill(metaObject, name, Date::new, Date.class);
            }
        }

    }
    /**
     * 按字段类型注册自动填充（自定义值，经类型转换后填充）。
     *
     * @param metaObject 元对象
     * @param name       字段名
     * @param value      待填充的值
     * @param action     操作类型（新增/更新）
     */
    @SuppressWarnings("unchecked")
    private void registerField(MetaObject metaObject, String name, Object value, Action action) {
        Class<?> type = metaObject.getGetterType(name);
        if(action == CREATE) {
            this.strictInsertFill(metaObject, name, (Supplier) () -> Converter.convertIfNecessary(value, type), type);
            return;
        }
        metaObject.setValue(name, null);
        this.strictUpdateFill(metaObject, name, (Supplier) () -> Converter.convertIfNecessary(value, type), type);
    }

}
