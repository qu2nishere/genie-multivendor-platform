// Tài khoản vừa bị đình chỉ (UC-ADM-03; plan 2026-12-24 SL01.06)
package com.genie.auth.profile.event;

/** Phát trong transaction đình chỉ, listener chạy SAU commit. Không mang lý do: lý do chỉ nằm trong nhật ký. */
public record AccountSuspendedEvent(Long userId) {
}
