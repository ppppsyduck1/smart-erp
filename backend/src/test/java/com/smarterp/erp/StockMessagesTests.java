package com.smarterp.erp;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class StockMessagesTests {
    @Test
    void negativeAckKeepsMovementPendingAndRetryCanSucceed() throws Exception {
        JdbcTemplate db = mock(JdbcTemplate.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        StockMessages outbox = new StockMessages(db,rabbit,redis);
        when(db.queryForList(anyString(),eq(Long.class))).thenReturn(List.of(17L));
        for (boolean ack : new boolean[]{false,true}) {
            doAnswer(call -> {
                CorrelationData receipt = call.getArgument(3);
                receipt.getFuture().complete(new CorrelationData.Confirm(ack,null));
                return null;
            }).when(rabbit).convertAndSend(eq(""),eq(StockMessages.EVENTS),eq("17"),any(CorrelationData.class));
            if (ack) outbox.publish();
            else {
                assertThrows(IllegalStateException.class,outbox::publish);
                verify(db,never()).update(anyString(),eq(17L));
            }
        }
        verify(db).update(anyString(),eq(17L));
        outbox.invalidate("17");
        outbox.invalidate("17");
        verify(redis,times(2)).delete(StockAlerts.CACHE_KEY);
    }
}
