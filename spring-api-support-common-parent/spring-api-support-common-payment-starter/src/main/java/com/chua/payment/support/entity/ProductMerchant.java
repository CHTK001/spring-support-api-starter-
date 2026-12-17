package com.chua.payment.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Generated;

@TableName(value="pay_product_merchant")
public class ProductMerchant {
    @TableId(value="pay_product_merchant_id", type=IdType.AUTO)
    private Long id;
    @TableField(value="pay_product_merchant_product_id")
    private Long productId;
    @TableField(value="pay_product_merchant_merchant_id")
    private Long merchantId;

    @Generated
    public ProductMerchant() {
    }

    @Generated
    public Long getId() {
        return this.id;
    }

    @Generated
    public Long getProductId() {
        return this.productId;
    }

    @Generated
    public Long getMerchantId() {
        return this.merchantId;
    }

    @Generated
    public void setId(Long id) {
        this.id = id;
    }

    @Generated
    public void setProductId(Long productId) {
        this.productId = productId;
    }

    @Generated
    public void setMerchantId(Long merchantId) {
        this.merchantId = merchantId;
    }

    @Generated
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (!(o instanceof ProductMerchant)) {
            return false;
        }
        ProductMerchant other = (ProductMerchant)o;
        if (!other.canEqual(this)) {
            return false;
        }
        Long this$id = this.getId();
        Long other$id = other.getId();
        if (this$id == null ? other$id != null : !((Object)this$id).equals(other$id)) {
            return false;
        }
        Long this$productId = this.getProductId();
        Long other$productId = other.getProductId();
        if (this$productId == null ? other$productId != null : !((Object)this$productId).equals(other$productId)) {
            return false;
        }
        Long this$merchantId = this.getMerchantId();
        Long other$merchantId = other.getMerchantId();
        return !(this$merchantId == null ? other$merchantId != null : !((Object)this$merchantId).equals(other$merchantId));
    }

    @Generated
    protected boolean canEqual(Object other) {
        return other instanceof ProductMerchant;
    }

    @Generated
    public int hashCode() {
        int PRIME = 59;
        int result = 1;
        Long $id = this.getId();
        result = result * 59 + ($id == null ? 43 : ((Object)$id).hashCode());
        Long $productId = this.getProductId();
        result = result * 59 + ($productId == null ? 43 : ((Object)$productId).hashCode());
        Long $merchantId = this.getMerchantId();
        result = result * 59 + ($merchantId == null ? 43 : ((Object)$merchantId).hashCode());
        return result;
    }

    @Generated
    public String toString() {
        return "ProductMerchant(id=" + this.getId() + ", productId=" + this.getProductId() + ", merchantId=" + this.getMerchantId() + ")";
    }
}

