package com.genie.social.review.domain;

/**
 * Enum ReviewReportStatus — ENTITY.md Phụ lục A (V30, plan 2026-11-28 C7 D9). ← ReviewReport.status
 * <ul>
 *   <li>{@code PENDING} — chờ nhân viên kiểm duyệt;</li>
 *   <li>{@code RESOLVED_HIDDEN} — đã ẩn đánh giá;</li>
 *   <li>{@code RESOLVED_KEPT} — "Giữ hiển thị" (báo cáo không đúng).</li>
 * </ul>
 */
public enum ReviewReportStatus { PENDING, RESOLVED_HIDDEN, RESOLVED_KEPT }
