package com.genie.order.order.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
class OrderPorts {
    @Bean
    @ConditionalOnMissingBean(CancellationRefunds.class)
    CancellationRefunds cancellationRefunds(JdbcTemplate jdbc) {
        return (id, reason) -> jdbc.update("""
                insert into admin_notifications(type, title, content, is_read, created_at, updated_at)
                values ('SYSTEM_ALERT', ?, ?, false, now(), now())
                """, "Đơn " + id + " cần hoàn tiền", reason);
    }
}
