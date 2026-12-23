// Nhắc nhân viên khoản đòi hãng chờ xác minh quá 24 / 48 giờ (policy 10.6; plan sửa sổ cái L04.03)
package com.genie.support.lost.application;

import com.genie.notification.admin.application.AdminInboxFacade;
import com.genie.notification.admin.application.StaffAlertKind;
import com.genie.payment.claim.application.CarrierClaimFacade;
import com.genie.payment.claim.application.CarrierClaimFacade.ClaimView;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Mỗi mốc một lần: xét mốc 48 giờ trước, nên khoản đã quá 48 giờ mà chưa nhắc lần nào chỉ nhận một lời nhắc. */
@Component
public class LostParcelReminderJob {

    static final int BATCH = 100;

    private final CarrierClaimFacade claims;
    private final AdminInboxFacade staff;

    public LostParcelReminderJob(CarrierClaimFacade claims, AdminInboxFacade staff) {
        this.claims = claims;
        this.staff = staff;
    }

    @Scheduled(fixedDelayString = "${genie.payment.carrier-claim-reminder-interval:PT15M}", initialDelayString = "PT5M")
    public void scheduled() {
        run();
    }

    /** Một lượt; trả số lời nhắc đã gửi. */
    public int run() {
        int sent = 0;
        for (ClaimView c : claims.takeDueReminders(2, 48, BATCH)) {
            remind(c, 48);
            sent++;
        }
        for (ClaimView c : claims.takeDueReminders(1, 24, BATCH)) {
            remind(c, 24);
            sent++;
        }
        return sent;
    }

    private void remind(ClaimView c, int hours) {
        staff.raiseNow(StaffAlertKind.SYSTEM_ALERT, "Hàng thất lạc chờ xác minh quá " + hours + " giờ",
                "Khoản đòi #" + c.id() + " (" + c.carrierType() + ", "
                        + ("LOST_OUTBOUND".equals(c.kind()) ? "mất khi đi giao" : "mất trên đường trả về")
                        + ") vẫn chờ xác minh. Khách và shop đang chờ kết quả.", "/admin/carrier-claims");
    }
}
