/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.baomidou.mybatisplus.annotation.IdType
 *  com.baomidou.mybatisplus.annotation.TableId
 *  com.baomidou.mybatisplus.annotation.TableName
 *  lombok.Generated
 */
package com.chua.starter.server.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Generated;

@TableName(value="ms_server_push_config")
public class MsServerPushConfig {
    @TableId(type=IdType.AUTO)
    private Long id;
    private Long hostId;
    private String section;
    private Integer enabled;
    private Long intervalMs;
    private LocalDateTime updateTime;

    @Generated
    public MsServerPushConfig() {
    }

    @Generated
    public Long getId() {
        return this.id;
    }

    @Generated
    public Long getHostId() {
        return this.hostId;
    }

    @Generated
    public String getSection() {
        return this.section;
    }

    @Generated
    public Integer getEnabled() {
        return this.enabled;
    }

    @Generated
    public Long getIntervalMs() {
        return this.intervalMs;
    }

    @Generated
    public LocalDateTime getUpdateTime() {
        return this.updateTime;
    }

    @Generated
    public void setId(Long id) {
        this.id = id;
    }

    @Generated
    public void setHostId(Long hostId) {
        this.hostId = hostId;
    }

    @Generated
    public void setSection(String section) {
        this.section = section;
    }

    @Generated
    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    @Generated
    public void setIntervalMs(Long intervalMs) {
        this.intervalMs = intervalMs;
    }

    @Generated
    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    @Generated
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (!(o instanceof MsServerPushConfig)) {
            return false;
        }
        MsServerPushConfig other = (MsServerPushConfig)o;
        if (!other.canEqual(this)) {
            return false;
        }
        Long this$id = this.getId();
        Long other$id = other.getId();
        if (this$id == null ? other$id != null : !((Object)this$id).equals(other$id)) {
            return false;
        }
        Long this$hostId = this.getHostId();
        Long other$hostId = other.getHostId();
        if (this$hostId == null ? other$hostId != null : !((Object)this$hostId).equals(other$hostId)) {
            return false;
        }
        Integer this$enabled = this.getEnabled();
        Integer other$enabled = other.getEnabled();
        if (this$enabled == null ? other$enabled != null : !((Object)this$enabled).equals(other$enabled)) {
            return false;
        }
        Long this$intervalMs = this.getIntervalMs();
        Long other$intervalMs = other.getIntervalMs();
        if (this$intervalMs == null ? other$intervalMs != null : !((Object)this$intervalMs).equals(other$intervalMs)) {
            return false;
        }
        String this$section = this.getSection();
        String other$section = other.getSection();
        if (this$section == null ? other$section != null : !this$section.equals(other$section)) {
            return false;
        }
        LocalDateTime this$updateTime = this.getUpdateTime();
        LocalDateTime other$updateTime = other.getUpdateTime();
        return !(this$updateTime == null ? other$updateTime != null : !((Object)this$updateTime).equals(other$updateTime));
    }

    @Generated
    protected boolean canEqual(Object other) {
        return other instanceof MsServerPushConfig;
    }

    @Generated
    public int hashCode() {
        int PRIME = 59;
        int result = 1;
        Long $id = this.getId();
        result = result * 59 + ($id == null ? 43 : ((Object)$id).hashCode());
        Long $hostId = this.getHostId();
        result = result * 59 + ($hostId == null ? 43 : ((Object)$hostId).hashCode());
        Integer $enabled = this.getEnabled();
        result = result * 59 + ($enabled == null ? 43 : ((Object)$enabled).hashCode());
        Long $intervalMs = this.getIntervalMs();
        result = result * 59 + ($intervalMs == null ? 43 : ((Object)$intervalMs).hashCode());
        String $section = this.getSection();
        result = result * 59 + ($section == null ? 43 : $section.hashCode());
        LocalDateTime $updateTime = this.getUpdateTime();
        result = result * 59 + ($updateTime == null ? 43 : ((Object)$updateTime).hashCode());
        return result;
    }

    @Generated
    public String toString() {
        return "MsServerPushConfig(id=" + this.getId() + ", hostId=" + this.getHostId() + ", section=" + this.getSection() + ", enabled=" + this.getEnabled() + ", intervalMs=" + this.getIntervalMs() + ", updateTime=" + String.valueOf(this.getUpdateTime()) + ")";
    }
}

