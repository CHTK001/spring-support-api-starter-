package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Generated;

@TableName(value="pay_product_ext")
public class ProductExt {
    @TableId(value="pay_product_ext_product_id", type=IdType.INPUT)
    private Long productId;
    @TableField(value="pay_product_ext_unit")
    private String unit;
    @TableField(value="pay_product_ext_images")
    private String images;
    @TableField(value="pay_product_ext_creator_id")
    private Long creatorId;
    @TableField(value="pay_product_ext_creator_name")
    private String creatorName;
    @TableField(value="pay_product_ext_owner_id")
    private Long ownerId;
    @TableField(value="pay_product_ext_owner_name")
    private String ownerName;
    @TableField(value="pay_product_ext_audit_status")
    private String auditStatus;
    @TableField(value="pay_product_ext_auditor")
    private String auditor;
    @TableField(value="pay_product_ext_audit_remark")
    private String auditRemark;
    @TableField(value="pay_product_ext_audited_at")
    private LocalDateTime auditedAt;
    @TableField(value="pay_product_ext_sale_count")
    private Integer saleCount;
    @TableField(value="pay_product_ext_sale_amount")
    private BigDecimal saleAmount;
    @TableField(value="pay_product_ext_created_at", fill=FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(value="pay_product_ext_updated_at", fill=FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @Generated
    public ProductExt() {
    }

    @Generated
    public Long getProductId() {
        return this.productId;
    }

    @Generated
    public String getUnit() {
        return this.unit;
    }

    @Generated
    public String getImages() {
        return this.images;
    }

    @Generated
    public Long getCreatorId() {
        return this.creatorId;
    }

    @Generated
    public String getCreatorName() {
        return this.creatorName;
    }

    @Generated
    public Long getOwnerId() {
        return this.ownerId;
    }

    @Generated
    public String getOwnerName() {
        return this.ownerName;
    }

    @Generated
    public String getAuditStatus() {
        return this.auditStatus;
    }

    @Generated
    public String getAuditor() {
        return this.auditor;
    }

    @Generated
    public String getAuditRemark() {
        return this.auditRemark;
    }

    @Generated
    public LocalDateTime getAuditedAt() {
        return this.auditedAt;
    }

    @Generated
    public Integer getSaleCount() {
        return this.saleCount;
    }

    @Generated
    public BigDecimal getSaleAmount() {
        return this.saleAmount;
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
    public void setProductId(Long productId) {
        this.productId = productId;
    }

    @Generated
    public void setUnit(String unit) {
        this.unit = unit;
    }

    @Generated
    public void setImages(String images) {
        this.images = images;
    }

    @Generated
    public void setCreatorId(Long creatorId) {
        this.creatorId = creatorId;
    }

    @Generated
    public void setCreatorName(String creatorName) {
        this.creatorName = creatorName;
    }

    @Generated
    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }

    @Generated
    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    @Generated
    public void setAuditStatus(String auditStatus) {
        this.auditStatus = auditStatus;
    }

    @Generated
    public void setAuditor(String auditor) {
        this.auditor = auditor;
    }

    @Generated
    public void setAuditRemark(String auditRemark) {
        this.auditRemark = auditRemark;
    }

    @Generated
    public void setAuditedAt(LocalDateTime auditedAt) {
        this.auditedAt = auditedAt;
    }

    @Generated
    public void setSaleCount(Integer saleCount) {
        this.saleCount = saleCount;
    }

    @Generated
    public void setSaleAmount(BigDecimal saleAmount) {
        this.saleAmount = saleAmount;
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
        if (!(o instanceof ProductExt)) {
            return false;
        }
        ProductExt other = (ProductExt)o;
        if (!other.canEqual(this)) {
            return false;
        }
        Long this$productId = this.getProductId();
        Long other$productId = other.getProductId();
        if (this$productId == null ? other$productId != null : !((Object)this$productId).equals(other$productId)) {
            return false;
        }
        Long this$creatorId = this.getCreatorId();
        Long other$creatorId = other.getCreatorId();
        if (this$creatorId == null ? other$creatorId != null : !((Object)this$creatorId).equals(other$creatorId)) {
            return false;
        }
        Long this$ownerId = this.getOwnerId();
        Long other$ownerId = other.getOwnerId();
        if (this$ownerId == null ? other$ownerId != null : !((Object)this$ownerId).equals(other$ownerId)) {
            return false;
        }
        Integer this$saleCount = this.getSaleCount();
        Integer other$saleCount = other.getSaleCount();
        if (this$saleCount == null ? other$saleCount != null : !((Object)this$saleCount).equals(other$saleCount)) {
            return false;
        }
        String this$unit = this.getUnit();
        String other$unit = other.getUnit();
        if (this$unit == null ? other$unit != null : !this$unit.equals(other$unit)) {
            return false;
        }
        String this$images = this.getImages();
        String other$images = other.getImages();
        if (this$images == null ? other$images != null : !this$images.equals(other$images)) {
            return false;
        }
        String this$creatorName = this.getCreatorName();
        String other$creatorName = other.getCreatorName();
        if (this$creatorName == null ? other$creatorName != null : !this$creatorName.equals(other$creatorName)) {
            return false;
        }
        String this$ownerName = this.getOwnerName();
        String other$ownerName = other.getOwnerName();
        if (this$ownerName == null ? other$ownerName != null : !this$ownerName.equals(other$ownerName)) {
            return false;
        }
        String this$auditStatus = this.getAuditStatus();
        String other$auditStatus = other.getAuditStatus();
        if (this$auditStatus == null ? other$auditStatus != null : !this$auditStatus.equals(other$auditStatus)) {
            return false;
        }
        String this$auditor = this.getAuditor();
        String other$auditor = other.getAuditor();
        if (this$auditor == null ? other$auditor != null : !this$auditor.equals(other$auditor)) {
            return false;
        }
        String this$auditRemark = this.getAuditRemark();
        String other$auditRemark = other.getAuditRemark();
        if (this$auditRemark == null ? other$auditRemark != null : !this$auditRemark.equals(other$auditRemark)) {
            return false;
        }
        LocalDateTime this$auditedAt = this.getAuditedAt();
        LocalDateTime other$auditedAt = other.getAuditedAt();
        if (this$auditedAt == null ? other$auditedAt != null : !((Object)this$auditedAt).equals(other$auditedAt)) {
            return false;
        }
        BigDecimal this$saleAmount = this.getSaleAmount();
        BigDecimal other$saleAmount = other.getSaleAmount();
        if (this$saleAmount == null ? other$saleAmount != null : !((Object)this$saleAmount).equals(other$saleAmount)) {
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
        return other instanceof ProductExt;
    }

    @Generated
    public int hashCode() {
        int PRIME = 59;
        int result = 1;
        Long $productId = this.getProductId();
        result = result * 59 + ($productId == null ? 43 : ((Object)$productId).hashCode());
        Long $creatorId = this.getCreatorId();
        result = result * 59 + ($creatorId == null ? 43 : ((Object)$creatorId).hashCode());
        Long $ownerId = this.getOwnerId();
        result = result * 59 + ($ownerId == null ? 43 : ((Object)$ownerId).hashCode());
        Integer $saleCount = this.getSaleCount();
        result = result * 59 + ($saleCount == null ? 43 : ((Object)$saleCount).hashCode());
        String $unit = this.getUnit();
        result = result * 59 + ($unit == null ? 43 : $unit.hashCode());
        String $images = this.getImages();
        result = result * 59 + ($images == null ? 43 : $images.hashCode());
        String $creatorName = this.getCreatorName();
        result = result * 59 + ($creatorName == null ? 43 : $creatorName.hashCode());
        String $ownerName = this.getOwnerName();
        result = result * 59 + ($ownerName == null ? 43 : $ownerName.hashCode());
        String $auditStatus = this.getAuditStatus();
        result = result * 59 + ($auditStatus == null ? 43 : $auditStatus.hashCode());
        String $auditor = this.getAuditor();
        result = result * 59 + ($auditor == null ? 43 : $auditor.hashCode());
        String $auditRemark = this.getAuditRemark();
        result = result * 59 + ($auditRemark == null ? 43 : $auditRemark.hashCode());
        LocalDateTime $auditedAt = this.getAuditedAt();
        result = result * 59 + ($auditedAt == null ? 43 : ((Object)$auditedAt).hashCode());
        BigDecimal $saleAmount = this.getSaleAmount();
        result = result * 59 + ($saleAmount == null ? 43 : ((Object)$saleAmount).hashCode());
        LocalDateTime $createdAt = this.getCreatedAt();
        result = result * 59 + ($createdAt == null ? 43 : ((Object)$createdAt).hashCode());
        LocalDateTime $updatedAt = this.getUpdatedAt();
        result = result * 59 + ($updatedAt == null ? 43 : ((Object)$updatedAt).hashCode());
        return result;
    }

    @Generated
    public String toString() {
        return "ProductExt(productId=" + this.getProductId() + ", unit=" + this.getUnit() + ", images=" + this.getImages() + ", creatorId=" + this.getCreatorId() + ", creatorName=" + this.getCreatorName() + ", ownerId=" + this.getOwnerId() + ", ownerName=" + this.getOwnerName() + ", auditStatus=" + this.getAuditStatus() + ", auditor=" + this.getAuditor() + ", auditRemark=" + this.getAuditRemark() + ", auditedAt=" + String.valueOf(this.getAuditedAt()) + ", saleCount=" + this.getSaleCount() + ", saleAmount=" + String.valueOf(this.getSaleAmount()) + ", createdAt=" + String.valueOf(this.getCreatedAt()) + ", updatedAt=" + String.valueOf(this.getUpdatedAt()) + ")";
    }
}

