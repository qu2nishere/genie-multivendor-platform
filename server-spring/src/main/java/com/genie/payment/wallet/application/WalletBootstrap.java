// Tạo ví shop ngay sau khi mở shop (cổng ShopBootstrapContributor của vendor — UC-VND-01 b4; plan C3 D16)
package com.genie.payment.wallet.application;

import com.genie.vendor.shop.application.ShopBootstrapContributor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Idempotent (ví đã có → không làm gì) — vendor gọi sau commit, transaction riêng. */
@Component
public class WalletBootstrap implements ShopBootstrapContributor {

    private final WalletPoster wallets;
    private final TransactionTemplate tx;

    public WalletBootstrap(WalletPoster wallets, PlatformTransactionManager txManager) {
        this.wallets = wallets;
        this.tx = new TransactionTemplate(txManager);
    }

    @Override
    public void onShopRegistered(long shopId, long vendorUserId) {
        tx.executeWithoutResult(s -> wallets.ensureWallet(vendorUserId));
    }
}
