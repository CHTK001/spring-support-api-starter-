package com.chua.payment.support.wallet;

import com.chua.payment.support.lock.PaymentIdempotentSupport;
import com.chua.payment.wallet.WalletIdempotency;

import java.util.Objects;

/**
 * {@link WalletIdempotency} 的支付域适配器：复用 {@code payment:wallet:idempotent} 场景。
 *
 * <p>{@link PaymentIdempotentSupport#execute(String, String, java.util.function.Supplier)}
 * 重放/处理中返回 {@code null}，用哨兵对象区分「业务体真的返回 null」与「未执行」。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public class PaymentWalletIdempotency implements WalletIdempotency {

    /**
     * 钱包动账幂等场景名；与既有 `WalletAccountServiceImpl` 使用的场景一致。
     */
    public static final String SCENE = "payment:wallet:idempotent";

    private static final Object APPLIED = new Object();

    private final PaymentIdempotentSupport idempotentSupport;

    /**
     * 构造幂等适配器。
     *
     * @param idempotentSupport 支付域幂等门面
     */
    public PaymentWalletIdempotency(PaymentIdempotentSupport idempotentSupport) {
        this.idempotentSupport = Objects.requireNonNull(idempotentSupport, "幂等门面不能为空");
    }

    @Override
    public boolean execute(String key, Runnable work) {
        Object marker = idempotentSupport.execute(SCENE, key, () -> {
            work.run();
            return APPLIED;
        });
        return marker != null;
    }
}
