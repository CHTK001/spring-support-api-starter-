package com.chua.payment.support.wallet;

import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.enums.MerchantStatus;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.wallet.WalletMerchantGate;

import java.util.Objects;

/**
 * 商户钱包闸门实现：读商户台账判断「已激活且开启钱包」。
 *
 * <p>商户是否可用钱包属于商户业务，utils 不得读表，因此由本模块实现该端口。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class MerchantWalletGate implements WalletMerchantGate {

    private final MerchantMapper merchantMapper;

    /**
     * 构造商户钱包闸门。
     *
     * @param merchantMapper 商户映射器
     */
    public MerchantWalletGate(MerchantMapper merchantMapper) {
        this.merchantMapper = merchantMapper;
    }

    @Override
    public boolean walletEnabled(long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        return merchant != null
                && Objects.equals(MerchantStatus.ACTIVE.getCode(), merchant.getStatus())
                && Boolean.TRUE.equals(merchant.getPaymentWalletEnabled());
    }
}
