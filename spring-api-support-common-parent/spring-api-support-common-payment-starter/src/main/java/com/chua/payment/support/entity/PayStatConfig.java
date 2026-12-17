package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Generated;

@TableName(value="pay_stat_config")
public class PayStatConfig {
    @TableId(value="pay_stat_config_id", type=IdType.AUTO)
    private Long id;
    @TableField(value="pay_stat_config_menu_key")
    private String menuKey;
    @TableField(value="pay_stat_config_metric_keys")
    private String metricKeys;
    @TableField(value="pay_stat_config_window_type")
    private String windowType;
    @TableField(value="pay_stat_config_interval_seconds")
    private Integer intervalSeconds;
    @TableField(value="pay_stat_config_enabled")
    private Boolean enabled;
    @TableField(value="pay_stat_config_remark")
    private String remark;
    @TableField(value="pay_stat_config_created_at", fill=FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(value="pay_stat_config_updated_at", fill=FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @Generated
    public PayStatConfig() {
    }

    @Generated
    public Long getId() {
        return this.id;
    }

    @Generated
    public String getMenuKey() {
        return this.menuKey;
    }

    @Generated
    public String getMetricKeys() {
        return this.metricKeys;
    }

    @Generated
    public String getWindowType() {
        return this.windowType;
    }

    @Generated
    public Integer getIntervalSeconds() {
        return this.intervalSeconds;
    }

    @Generated
    public Boolean getEnabled() {
        return this.enabled;
    }

    @Generated
    public String getRemark() {
        return this.remark;
    }

    @Generated
    public LocalDateTime getCreatedAt() {
        return this.createdAt;
    }

    @Generated
    public LocalDateTime getUpdatedAt() {
        return this.updatedAt;
    }

    @Generated
    public void setId(Long id) {
        this.id = id;
    }

    @Generated
    public void setMenuKey(String menuKey) {
        this.menuKey = menuKey;
    }

    @Generated
    public void setMetricKeys(String metricKeys) {
        this.metricKeys = metricKeys;
    }

    @Generated
    public void setWindowType(String windowType) {
        this.windowType = windowType;
    }

    @Generated
    public void setIntervalSeconds(Integer intervalSeconds) {
        this.intervalSeconds = intervalSeconds;
    }

    @Generated
    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    @Generated
    public void setRemark(String remark) {
        this.remark = remark;
    }

    @Generated
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Generated
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Generated
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (!(o instanceof PayStatConfig)) {
            return false;
        }
        PayStatConfig other = (PayStatConfig)o;
        if (!other.canEqual(this)) {
            return false;
        }
        Long this$id = this.getId();
        Long other$id = other.getId();
        if (this$id == null ? other$id != null : !((Object)this$id).equals(other$id)) {
            return false;
        }
        Integer this$intervalSeconds = this.getIntervalSeconds();
        Integer other$intervalSeconds = other.getIntervalSeconds();
        if (this$intervalSeconds == null ? other$intervalSeconds != null : !((Object)this$intervalSeconds).equals(other$intervalSeconds)) {
            return false;
        }
        Boolean this$enabled = this.getEnabled();
        Boolean other$enabled = other.getEnabled();
        if (this$enabled == null ? other$enabled != null : !((Object)this$enabled).equals(other$enabled)) {
            return false;
        }
        String this$menuKey = this.getMenuKey();
        String other$menuKey = other.getMenuKey();
        if (this$menuKey == null ? other$menuKey != null : !this$menuKey.equals(other$menuKey)) {
            return false;
        }
        String this$metricKeys = this.getMetricKeys();
        String other$metricKeys = other.getMetricKeys();
        if (this$metricKeys == null ? other$metricKeys != null : !this$metricKeys.equals(other$metricKeys)) {
            return false;
        }
        String this$windowType = this.getWindowType();
        String other$windowType = other.getWindowType();
        if (this$windowType == null ? other$windowType != null : !this$windowType.equals(other$windowType)) {
            return false;
        }
        String this$remark = this.getRemark();
        String other$remark = other.getRemark();
        if (this$remark == null ? other$remark != null : !this$remark.equals(other$remark)) {
            return false;
        }
        LocalDateTime this$createdAt = this.getCreatedAt();
        LocalDateTime other$createdAt = other.getCreatedAt();
        if (this$createdAt == null ? other$createdAt != null : !((Object)this$createdAt).equals(other$createdAt)) {
            return false;
        }
        LocalDateTime this$updatedAt = this.getUpdatedAt();
        LocalDateTime other$updatedAt = other.getUpdatedAt();
        return !(this$updatedAt == null ? other$updatedAt != null : !((Object)this$updatedAt).equals(other$updatedAt));
    }

    @Generated
    protected boolean canEqual(Object other) {
        return other instanceof PayStatConfig;
    }

    @Generated
    public int hashCode() {
        int PRIME = 59;
        int result = 1;
        Long $id = this.getId();
        result = result * 59 + ($id == null ? 43 : ((Object)$id).hashCode());
        Integer $intervalSeconds = this.getIntervalSeconds();
        result = result * 59 + ($intervalSeconds == null ? 43 : ((Object)$intervalSeconds).hashCode());
        Boolean $enabled = this.getEnabled();
        result = result * 59 + ($enabled == null ? 43 : ((Object)$enabled).hashCode());
        String $menuKey = this.getMenuKey();
        result = result * 59 + ($menuKey == null ? 43 : $menuKey.hashCode());
        String $metricKeys = this.getMetricKeys();
        result = result * 59 + ($metricKeys == null ? 43 : $metricKeys.hashCode());
        String $windowType = this.getWindowType();
        result = result * 59 + ($windowType == null ? 43 : $windowType.hashCode());
        String $remark = this.getRemark();
        result = result * 59 + ($remark == null ? 43 : $remark.hashCode());
        LocalDateTime $createdAt = this.getCreatedAt();
        result = result * 59 + ($createdAt == null ? 43 : ((Object)$createdAt).hashCode());
        LocalDateTime $updatedAt = this.getUpdatedAt();
        result = result * 59 + ($updatedAt == null ? 43 : ((Object)$updatedAt).hashCode());
        return result;
    }

    @Generated
    public String toString() {
        return "PayStatConfig(id=" + this.getId() + ", menuKey=" + this.getMenuKey() + ", metricKeys=" + this.getMetricKeys() + ", windowType=" + this.getWindowType() + ", intervalSeconds=" + this.getIntervalSeconds() + ", enabled=" + this.getEnabled() + ", remark=" + this.getRemark() + ", createdAt=" + String.valueOf(this.getCreatedAt()) + ", updatedAt=" + String.valueOf(this.getUpdatedAt()) + ")";
    }
}

