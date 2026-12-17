package com.smarterp.erp;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.concurrent.TimeUnit;

@Configuration
@Profile("messaging")
@EnableScheduling
public class StockMessages {
    static final String EVENTS = "smarterp.stock.changed";
    static final String DEAD = EVENTS + ".dead";
    private final JdbcTemplate db;
    private final RabbitTemplate rabbit;
    private final StringRedisTemplate redis;

    public StockMessages(JdbcTemplate db, RabbitTemplate rabbit, StringRedisTemplate redis) {
        this.db = db;
        this.rabbit = rabbit;
        this.redis = redis;
    }

    @Bean
    Queue stockEvents() {
        return QueueBuilder.durable(EVENTS).deadLetterExchange("").deadLetterRoutingKey(DEAD).build();
    }

    @Bean
    Queue deadStockEvents() {
        return QueueBuilder.durable(DEAD).build();
    }

    // The movement row is also the outbox. Only committed movements can be seen here.
    @Scheduled(fixedDelayString = "${erp.poll-ms:3000}")
    public void publish() throws Exception {
        var pending = db.queryForList(
                "SELECT id FROM erp_movement WHERE published_at IS NULL ORDER BY id LIMIT 100", Long.class);
        for (Long id : pending) {
            CorrelationData receipt = new CorrelationData();
            rabbit.convertAndSend("",EVENTS,id.toString(),receipt);
            if (!receipt.getFuture().get(5,TimeUnit.SECONDS).isAck() || receipt.getReturned()!=null)
                throw new IllegalStateException("库存消息未获确认 " + id);
            db.update("UPDATE erp_movement SET published_at=CURRENT_TIMESTAMP WHERE id=?",id);
        }
    }

    @RabbitListener(queues = EVENTS)
    public void invalidate(String movementId) {
        // Repeated or out-of-order delivery cannot change the stock balance.
        redis.delete(StockAlerts.CACHE_KEY);
    }
}
