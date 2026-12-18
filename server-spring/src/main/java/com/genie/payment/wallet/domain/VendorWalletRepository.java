package com.genie.payment.wallet.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VendorWalletRepository extends JpaRepository<VendorWallet, Long> {

    Optional<VendorWallet> findByVendorId(Long vendorId);

    /**
     * Có ví chưa — KHÔNG nạp entity vào persistence context. Dùng trước {@link #lockByVendorId}: nếu ví đã được nạp
     * (không khóa) trong transaction, truy vấn khóa trả lại đúng bản đã nạp với số dư / {@code version} cũ → ghi đè
     * bị từ chối (optimistic lock) khi nhiều lượt cộng ví chạy song song.
     */
    boolean existsByVendorId(Long vendorId);

    /** Khóa ví shop trước mọi thay đổi số dư (TS 10 — {@code SELECT … FOR UPDATE}; plan C3 N7). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM VendorWallet w WHERE w.vendorId = :vendorId")
    Optional<VendorWallet> lockByVendorId(@Param("vendorId") long vendorId);

    /** Tạo ví nếu chưa có (hai luồng cùng tạo → một dòng; UNIQUE vendor_id). */
    @org.springframework.data.jpa.repository.Modifying
    @Query(value = """
            INSERT INTO vendor_wallets (vendor_id, balance, pending_withdrawal, balance_hash, version, created_at, updated_at)
            VALUES (:vendorId, 0, 0, :hash, 0, now(), now()) ON CONFLICT (vendor_id) DO NOTHING""", nativeQuery = true)
    int insertIfAbsent(@Param("vendorId") long vendorId, @Param("hash") String hash);
}
