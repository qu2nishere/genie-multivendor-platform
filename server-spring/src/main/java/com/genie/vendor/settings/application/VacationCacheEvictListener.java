package com.genie.vendor.settings.application;

import com.genie.catalog.product.application.ProductDetailService;
import com.genie.vendor.shop.application.PublicShopService;
import com.genie.vendor.shop.event.ShopVacationChangedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sau commit bật / tắt nghỉ (plan C10 N6, D4): xóa cache trang shop công khai và trang chi tiết mọi sản phẩm của shop (băng
 * "Shop đang tạm nghỉ"). Voucher công khai do module promotion tự nghe cùng sự kiện. Rollback → không xóa.
 */
@Component
public class VacationCacheEvictListener {

    private final PublicShopService shops;
    private final ProductDetailService products;

    public VacationCacheEvictListener(PublicShopService shops, ProductDetailService products) {
        this.shops = shops;
        this.products = products;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChanged(ShopVacationChangedEvent e) {
        shops.evict(e.shopId());
        products.evictVendor(e.vendorUserId());
    }
}
