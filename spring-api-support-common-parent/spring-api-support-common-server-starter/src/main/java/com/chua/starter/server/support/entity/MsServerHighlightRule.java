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

@TableName(value="ms_server_highlight_rule")
public class MsServerHighlightRule {
    @TableId(type=IdType.AUTO)
    private Long id;
    private Long hostId;
    private String name;
    private Integer enabled;
    private Integer priority;
    private String matchField;
    private String matchOp;
    private String pattern;
    private String fgColor;
    private String bgColor;
    private Integer bold;
    private Integer hidden;
    private String createdBy;
    private LocalDateTime updateTime;

    @Generated
    public MsServerHighlightRule() {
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
    public String getName() {
        return this.name;
    }

    @Generated
    public Integer getEnabled() {
        return this.enabled;
    }

    @Generated
    public Integer getPriority() {
        return this.priority;
    }

    @Generated
    public String getMatchField() {
        return this.matchField;
    }

    @Generated
    public String getMatchOp() {
        return this.matchOp;
    }

    @Generated
    public String getPattern() {
        return this.pattern;
    }

    @Generated
    public String getFgColor() {
        return this.fgColor;
    }

    @Generated
    public String getBgColor() {
        return this.bgColor;
    }

    @Generated
    public Integer getBold() {
        return this.bold;
    }

    @Generated
    public Integer getHidden() {
        return this.hidden;
    }

    @Generated
    public String getCreatedBy() {
        return this.createdBy;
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
    public void setName(String name) {
        this.name = name;
    }

    @Generated
    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    @Generated
    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    @Generated
    public void setMatchField(String matchField) {
        this.matchField = matchField;
    }

    @Generated
    public void setMatchOp(String matchOp) {
        this.matchOp = matchOp;
    }

    @Generated
    public void setPattern(String pattern) {
        this.pattern = pattern;
    }

    @Generated
    public void setFgColor(String fgColor) {
        this.fgColor = fgColor;
    }

    @Generated
    public void setBgColor(String bgColor) {
        this.bgColor = bgColor;
    }

    @Generated
    public void setBold(Integer bold) {
        this.bold = bold;
    }

    @Generated
    public void setHidden(Integer hidden) {
        this.hidden = hidden;
    }

    @Generated
    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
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
        if (!(o instanceof MsServerHighlightRule)) {
            return false;
        }
        MsServerHighlightRule other = (MsServerHighlightRule)o;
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
        Integer this$priority = this.getPriority();
        Integer other$priority = other.getPriority();
        if (this$priority == null ? other$priority != null : !((Object)this$priority).equals(other$priority)) {
            return false;
        }
        Integer this$bold = this.getBold();
        Integer other$bold = other.getBold();
        if (this$bold == null ? other$bold != null : !((Object)this$bold).equals(other$bold)) {
            return false;
        }
        Integer this$hidden = this.getHidden();
        Integer other$hidden = other.getHidden();
        if (this$hidden == null ? other$hidden != null : !((Object)this$hidden).equals(other$hidden)) {
            return false;
        }
        String this$name = this.getName();
        String other$name = other.getName();
        if (this$name == null ? other$name != null : !this$name.equals(other$name)) {
            return false;
        }
        String this$matchField = this.getMatchField();
        String other$matchField = other.getMatchField();
        if (this$matchField == null ? other$matchField != null : !this$matchField.equals(other$matchField)) {
            return false;
        }
        String this$matchOp = this.getMatchOp();
        String other$matchOp = other.getMatchOp();
        if (this$matchOp == null ? other$matchOp != null : !this$matchOp.equals(other$matchOp)) {
            return false;
        }
        String this$pattern = this.getPattern();
        String other$pattern = other.getPattern();
        if (this$pattern == null ? other$pattern != null : !this$pattern.equals(other$pattern)) {
            return false;
        }
        String this$fgColor = this.getFgColor();
        String other$fgColor = other.getFgColor();
        if (this$fgColor == null ? other$fgColor != null : !this$fgColor.equals(other$fgColor)) {
            return false;
        }
        String this$bgColor = this.getBgColor();
        String other$bgColor = other.getBgColor();
        if (this$bgColor == null ? other$bgColor != null : !this$bgColor.equals(other$bgColor)) {
            return false;
        }
        String this$createdBy = this.getCreatedBy();
        String other$createdBy = other.getCreatedBy();
        if (this$createdBy == null ? other$createdBy != null : !this$createdBy.equals(other$createdBy)) {
            return false;
        }
        LocalDateTime this$updateTime = this.getUpdateTime();
        LocalDateTime other$updateTime = other.getUpdateTime();
        return !(this$updateTime == null ? other$updateTime != null : !((Object)this$updateTime).equals(other$updateTime));
    }

    @Generated
    protected boolean canEqual(Object other) {
        return other instanceof MsServerHighlightRule;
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
        Integer $priority = this.getPriority();
        result = result * 59 + ($priority == null ? 43 : ((Object)$priority).hashCode());
        Integer $bold = this.getBold();
        result = result * 59 + ($bold == null ? 43 : ((Object)$bold).hashCode());
        Integer $hidden = this.getHidden();
        result = result * 59 + ($hidden == null ? 43 : ((Object)$hidden).hashCode());
        String $name = this.getName();
        result = result * 59 + ($name == null ? 43 : $name.hashCode());
        String $matchField = this.getMatchField();
        result = result * 59 + ($matchField == null ? 43 : $matchField.hashCode());
        String $matchOp = this.getMatchOp();
        result = result * 59 + ($matchOp == null ? 43 : $matchOp.hashCode());
        String $pattern = this.getPattern();
        result = result * 59 + ($pattern == null ? 43 : $pattern.hashCode());
        String $fgColor = this.getFgColor();
        result = result * 59 + ($fgColor == null ? 43 : $fgColor.hashCode());
        String $bgColor = this.getBgColor();
        result = result * 59 + ($bgColor == null ? 43 : $bgColor.hashCode());
        String $createdBy = this.getCreatedBy();
        result = result * 59 + ($createdBy == null ? 43 : $createdBy.hashCode());
        LocalDateTime $updateTime = this.getUpdateTime();
        result = result * 59 + ($updateTime == null ? 43 : ((Object)$updateTime).hashCode());
        return result;
    }

    @Generated
    public String toString() {
        return "MsServerHighlightRule(id=" + this.getId() + ", hostId=" + this.getHostId() + ", name=" + this.getName() + ", enabled=" + this.getEnabled() + ", priority=" + this.getPriority() + ", matchField=" + this.getMatchField() + ", matchOp=" + this.getMatchOp() + ", pattern=" + this.getPattern() + ", fgColor=" + this.getFgColor() + ", bgColor=" + this.getBgColor() + ", bold=" + this.getBold() + ", hidden=" + this.getHidden() + ", createdBy=" + this.getCreatedBy() + ", updateTime=" + String.valueOf(this.getUpdateTime()) + ")";
    }
}

