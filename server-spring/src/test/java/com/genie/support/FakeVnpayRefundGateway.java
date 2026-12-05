package com.genie.support;

import com.genie.payment.vnpay.application.VnpayRefundGateway;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Cổng hoàn tiền VNPay giả cho IT (plan C8 U05.05): ghi lại lệnh đã gọi, trả kết quả đặt trước (mặc định thành công). */
public class FakeVnpayRefundGateway implements VnpayRefundGateway {

    private final List<RefundCall> calls = Collections.synchronizedList(new ArrayList<>());
    private volatile Outcome next;
    private volatile Outcome query;

    @Override
    public Outcome refund(RefundCall call) {
        calls.add(call);
        Outcome o = next;
        return o != null ? o : Outcome.success("FAKE-RF-" + call.requestId());
    }

    @Override
    public Outcome query(QueryCall call) {
        Outcome o = query;
        return o != null ? o : Outcome.pending("05", "đang xử lý");
    }

    /** Lần gọi kế tiếp trả {@code outcome} ({@code null} = thành công). */
    public void willReturn(Outcome outcome) {
        this.next = outcome;
    }

    public void queryReturns(Outcome outcome) {
        this.query = outcome;
    }

    public List<RefundCall> calls() {
        return List.copyOf(calls);
    }

    public void reset() {
        calls.clear();
        next = null;
        query = null;
    }
}
