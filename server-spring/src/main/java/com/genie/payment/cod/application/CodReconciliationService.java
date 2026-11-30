package com.genie.payment.cod.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.genie.common.audit.*;
import com.genie.common.error.*;
import com.genie.common.security.ClientInfo;
import com.genie.order.checkout.application.OrderPaymentFacade;
import com.genie.payment.escrow.application.EscrowFacade;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CodReconciliationService {
    private final JdbcTemplate jdbc;
    private final EscrowFacade escrow;
    private final OrderPaymentFacade orders;
    private final AuditLogger audit;
    private final Clock clock;
    private final ObjectMapper json;
    private static final String SELECT = """
            select id, remittance_code as code, carrier_type as carrier, received_amount, received_at,
            bank_reference,status,statement_file_name,lines_json::text as statement from cod_remittances
            """;

    public record Checked(String trackingCode,long amount,long fee,long statementAmount,Long orderId,
                          String orderCode,Long orderAmount,String result) {}
    public record Totals(long statementNet,long receivedAmount,int matchedCount,boolean isBalanced) {}
    public record Preview(List<Checked> lines,Totals totals) {}

    public org.springframework.data.domain.Page<Map<String,Object>> list(int page,int size) {
        var paging = org.springframework.data.domain.PageRequest.of(Math.max(page,1)-1,Math.clamp(size,1,100));
        var rows = jdbc.queryForList(SELECT+" order by received_at desc,id desc limit ? offset ?",
                paging.getPageSize(),paging.getOffset());
        rows.forEach(row -> row.remove("statement"));
        return new org.springframework.data.domain.PageImpl<>(rows,paging,jdbc.queryForObject("select count(*) from cod_remittances",Long.class));
    }

    public Map<String,Object> detail(long id) {
        var row = remittance(id,false);
        var statement = (String)row.remove("statement");
        if (statement != null) {
            try {
                var saved = json.readTree(statement);
                row.put("lines",saved.path("lines"));
                row.put("totals",saved.path("totals"));
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
        }
        return row;
    }

    private Map<String,Object> remittance(long id,boolean lock) {
        return jdbc.queryForList(SELECT+" where id=?"+(lock ? " for update" : ""),id).stream().findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly=true)
    public Preview preview(long id,List<CodStatementParser.Line> lines) {
        return check(remittance(id,false),lines,false);
    }

    private Preview check(Map<String,Object> batch,List<CodStatementParser.Line> lines,boolean lock) {
        if (lines==null || lines.isEmpty() || lines.size()>10000) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
        var found = new ArrayList<Checked>();
        var seen = new HashSet<String>();
        long net = 0;
        int matches = 0;
        for (var line : lines) {
            if (line == null || line.trackingCode()==null || line.trackingCode().isBlank() || line.amount()<0
                    || line.amount()>999999999999999L || line.fee()<0 || line.fee()>line.amount())
                throw new BusinessException(ErrorCode.VALIDATION_FAILED);
            var hits = jdbc.queryForList("""
                    select o.id,o.order_code,o.status,o.grand_total,o.funded_at from orders o
                    join shipment_trackings s on s.order_id=o.id where s.direction='OUTBOUND'
                    and s.carrier_type=? and s.tracking_code=? and o.payment_method='COD'
                    """+(lock ? " for update of o" : ""),batch.get("carrier"),line.trackingCode());
            var hit = hits.isEmpty() ? null : hits.getFirst();
            Long amount = hit == null ? null : ((Number)hit.get("grand_total")).longValue();
            String result;
            if (hit==null) result="NOT_FOUND";
            else if (!seen.add(line.trackingCode()) || hit.get("funded_at")!=null) result="ALREADY_RECONCILED";
            else if (!"DELIVERED".equals(hit.get("status"))) result="NOT_FOUND";
            else if (amount!=line.amount()) result="AMOUNT_MISMATCH";
            else { result="MATCHED"; matches++; }
            found.add(new Checked(line.trackingCode(),line.amount(),line.fee(),line.amount(),
                    hit==null ? null : ((Number)hit.get("id")).longValue(),hit==null ? null : (String)hit.get("order_code"),
                    amount,result));
            net=Math.addExact(net,line.amount()-line.fee());
        }
        long received=((Number)batch.get("received_amount")).longValue();
        var totals=new Totals(net,received,matches,net==received);
        if (net!=received) throw new BusinessException(ErrorCode.COD_UNBALANCED,Map.of("lines",found,"totals",totals));
        return new Preview(found,totals);
    }

    @Transactional
    public int confirm(long id,String file,List<CodStatementParser.Line> lines,long staff,ClientInfo client) {
        var batch=remittance(id,true);
        if ("DONE".equals(batch.get("status"))) {
            try { return json.readValue((String)batch.get("statement"),Preview.class).totals().matchedCount(); }
            catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
        }
        var checked=check(batch,lines,true);
        if (checked.totals.matchedCount()!=lines.size())
            throw new BusinessException(ErrorCode.COD_UNBALANCED,Map.of("lines",checked.lines,"totals",checked.totals));
        var now=OffsetDateTime.now(clock);
        for (var row:checked.lines) {
            var money=orders.moneyOf(List.of(row.orderId)).getFirst();
            escrow.fundCod(money,row.fee,now);
            orders.markCodRemitted(row.orderId,now);
        }
        try {
            jdbc.update("""
                    update cod_remittances set status='DONE', statement_file_name=?,lines_json=cast(? as jsonb),
                    reconciled_by_staff_id=?,reconciled_at=? where id=?
                    """,file,json.writeValueAsString(checked),staff,now,id);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
        audit.record(AuditAction.COD_RECONCILED,audit.resolve(staff),Long.toString(id),
                Map.of("funded_order_count",lines.size()),client,true);
        return lines.size();
    }
}
