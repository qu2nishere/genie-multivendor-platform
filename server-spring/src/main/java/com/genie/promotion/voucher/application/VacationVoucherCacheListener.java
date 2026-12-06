package com.genie.promotion.voucher.application;

import com.genie.vendor.shop.event.ShopVacationChangedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Shop bật / tắt tạm nghỉ (UC-VND-19 b3; plan C10 D3b): sau commit xóa danh sách voucher công khai (5.13) và bộ lọc "Shop có
 * voucher" để voucher của shop ẩn / hiện lại ngay, không chờ hết hạn cache 60 giây. Cạnh {@code promotion → vendor} chỉ đọc
 * sự kiện (vendor không import promotion — không vòng; README 2026-11-28 mục 3).
 */
@Component
public class VacationVoucherCacheListener {

    private final PromotionSearchPorts searchPorts;
    private final PublicVoucherCache publicCache;

    public VacationVoucherCacheListener(PromotionSearchPorts searchPorts, PublicVoucherCache publicCache) {
        this.searchPorts = searchPorts;
        this.publicCache = publicCache;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVacationChanged(ShopVacationChangedEvent e) {
        searchPorts.evictCache();
        publicCache.evictAll();
    }
}
