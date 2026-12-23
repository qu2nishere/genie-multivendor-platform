package com.genie.payment.wallet.domain;

import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VendorDebtRepository extends JpaRepository<VendorDebt, Long> {

    /** Khóa các khoản còn nợ, cũ nhất trước (người gọi đã khóa ví của shop). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM VendorDebt d WHERE d.vendorId = :vendorId "
            + "AND d.status = com.genie.payment.wallet.domain.VendorDebtStatus.OPEN ORDER BY d.id")
    List<VendorDebt> lockOpen(@Param("vendorId") long vendorId);
}
