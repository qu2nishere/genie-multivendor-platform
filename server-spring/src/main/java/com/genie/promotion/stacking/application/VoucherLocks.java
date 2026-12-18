package com.genie.promotion.stacking.application;

import com.genie.promotion.voucher.domain.Voucher;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Khóa voucher {@code SELECT … FOR UPDATE} theo id TĂNG DẦN và <b>đọc lại</b> trạng thái mới nhất (plan C6 D8). Cùng
 * transaction đặt hàng đã nạp voucher khi tính giá — khóa bằng truy vấn thường sẽ trả lại bản cũ trong persistence context,
 * nên dùng {@code refresh(…, PESSIMISTIC_WRITE)}.
 */
@Component
public class VoucherLocks {

    @PersistenceContext
    private EntityManager em;

    @Transactional(propagation = Propagation.MANDATORY)
    public Map<Long, Voucher> lock(Collection<Long> ids) {
        Map<Long, Voucher> out = new LinkedHashMap<>();
        for (Long id : new TreeSet<>(ids)) {
            Voucher v = em.find(Voucher.class, id);
            if (v != null) {
                em.refresh(v, LockModeType.PESSIMISTIC_WRITE);
                out.put(id, v);
            }
        }
        return out;
    }
}
