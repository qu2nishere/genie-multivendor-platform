package com.genie.shipping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.genie.common.domain.UserRole;
import com.genie.common.security.ClientInfo;
import com.genie.order.checkout.CheckoutTestSupport;
import com.genie.payment.cod.application.*;
import com.genie.payment.sepay.application.BankTransferMatcher;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties={"GHN_WEBHOOK_SECRET=c4-test","CARRIER_MODE=stub"})
class FulfillmentFlowIT extends CheckoutTestSupport {
    @Autowired CodRemittanceMatcher matcher;
    @Autowired CodReconciliationService reconciliation;

    @Test void codCheckoutThroughDeliveryAndRemittance() throws Exception {
        long buyer=buyer(), shop=data.shop(), address=data.address(buyer,79,"26740",true);
        data.pickup(shop,79,"26740");
        var sku=data.sku(shop,100000,8);
        long session=Long.parseLong(json(place(buyer,address,"COD",addLine(buyer,sku.variantId(),1))
                .andExpect(status().isCreated()).andReturn(),"$.data.id"));
        long order=jdbc.queryForObject("select id from orders where checkout_session_id=?",Long.class,session);
        String auth="Bearer "+jwtService.issue(shop,UserRole.VENDOR,1L).token();
        String path="/api/v1/seller/orders/"+order;
        mvc.perform(get("/api/v1/seller/orders").header("Authorization",auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.summary.counts.NEW").value(1));
        mvc.perform(get(path).header("Authorization","Bearer "+jwtService.issue(data.shop(),UserRole.VENDOR,1L).token()))
                .andExpect(status().isNotFound());
        for (String action : List.of("/confirm","/confirm","/prepare"))
            mvc.perform(post(path+action).header("Authorization",auth)).andExpect(status().isOk());
        mvc.perform(get(path+"/shipping-quotes").header("Authorization",auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
        var created=mvc.perform(post(path+"/shipments").header("Authorization",auth).header("Idempotency-Key","first")
                .contentType("application/json").content("{\"carrier\":\"GHN\"}"))
                .andExpect(status().isCreated()).andReturn();
        var tracking=json(created,"$.data.tracking_code");
        mvc.perform(post(path+"/shipments").header("Authorization",auth).header("Idempotency-Key","first"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.tracking_code").value(tracking));
        mvc.perform(post(path+"/shipments").header("Authorization",auth).header("Idempotency-Key","second"))
                .andExpect(status().isConflict());
        byte[] pdf=mvc.perform(get(path+"/shipping-label").header("Authorization",auth))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (var doc=org.apache.pdfbox.Loader.loadPDF(pdf)) {
            assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(doc)).contains("Đơn hàng",tracking);
        }
        String body="{\"OrderCode\":\""+tracking+"\",\"Status\":\"delivered\",\"Time\":\"2026-06-08T12:00:00Z\"}";
        mvc.perform(post("/api/v1/shipping/GHN/webhook/wrong").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        for(int n=0;n<2;n++) mvc.perform(post("/api/v1/shipping/GHN/webhook/c4-test")
                .contentType("application/json").content(body)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from shipment_events where shipment_id=(select id from shipment_trackings where order_id=?)",Integer.class,order)).isOne();
        String stale = body.replace("delivered","delivery_fail").replace("12:00:00","11:00:00");
        mvc.perform(post("/api/v1/shipping/GHN/webhook/c4-test").contentType("application/json").content(stale))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select status from orders where id=?",String.class,order)).isEqualTo("DELIVERED");
        long total=jdbc.queryForObject("select grand_total from orders where id=?",Long.class,order);
        long id=matcher.match(new BankTransferMatcher.Incoming(1,session,"IN",total-1000,"GHN COD",
                "BANK-"+session,null,OffsetDateTime.now(clock),null,null,null)).matchedId();
        var lines=List.of(new CodStatementParser.Line(tracking,total,1000));
        var missing = List.of(new CodStatementParser.Line("missing", total, 1000));
        assertThat(reconciliation.preview(id,missing).lines().getFirst().result()).isEqualTo("NOT_FOUND");
        var mismatch = List.of(new CodStatementParser.Line(tracking, total-1, 1000));
        var error = org.junit.jupiter.api.Assertions.assertThrows(com.genie.common.error.BusinessException.class,
                () -> reconciliation.preview(id,mismatch));
        assertThat(error.getErrorCode()).isEqualTo(com.genie.common.error.ErrorCode.COD_UNBALANCED);
        assertThat(error.getDetails().get("lines").toString()).contains("AMOUNT_MISMATCH");
        assertThat(((CodReconciliationService.Totals) error.getDetails().get("totals")).isBalanced()).isFalse();
        assertThat(reconciliation.preview(id,lines).totals().isBalanced()).isTrue();
        for(int n=0;n<2;n++) assertThat(reconciliation.confirm(id,"cod.csv",lines,shop,ClientInfo.system())).isOne();
        assertThat(reconciliation.preview(id,lines).lines().getFirst().result()).isEqualTo("ALREADY_RECONCILED");
        assertThat(jdbc.queryForObject("select status from escrow_ledgers where order_id=?",String.class,order)).isEqualTo("HELD");
        assertThat(jdbc.queryForObject("select status from orders where id=?",String.class,order)).isEqualTo("PAID");
    }
}
