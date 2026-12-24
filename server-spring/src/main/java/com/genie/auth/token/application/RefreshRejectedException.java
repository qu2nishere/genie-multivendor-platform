package com.genie.auth.token.application;

import com.genie.common.error.BusinessException;
import com.genie.common.error.ErrorCode;

/**
 * Làm mới phiên thất bại ({@code 401 GNE-SEC-4010}). {@code clearCookie = false} khi yêu cầu không kèm cookie nên không có gì để xóa.
 */
public class RefreshRejectedException extends BusinessException {

    private final boolean clearCookie;

    public RefreshRejectedException(boolean clearCookie) {
        super(ErrorCode.UNAUTHORIZED);
        this.clearCookie = clearCookie;
    }

    public boolean isClearCookie() {
        return clearCookie;
    }
}
