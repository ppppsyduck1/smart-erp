package com.smarterp.erp;

import com.smarterp.common.Result;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
public class StockAlerts {
    static final String CACHE_KEY = "smarterp:v1:depleted";
    private final JdbcTemplate db;
    private final StringRedisTemplate redis;
    private final boolean cache;

    public StockAlerts(JdbcTemplate db, StringRedisTemplate redis, Environment environment) {
        this.db = db;
        this.redis = redis;
        this.cache = environment.matchesProfiles("messaging");
    }

    @GetMapping("/api/erp/depleted")
    @PreAuthorize("hasAuthority('warehouse:read')")
    public Result<Long> depleted() {
        if (cache) {
            try {
                var values = redis.opsForValue();
                String value = values.get(CACHE_KEY);
                if (value != null) return Result.ok(Long.parseLong(value));
                long total = count();
                values.set(CACHE_KEY,Long.toString(total), Duration.ofSeconds(30));
                return Result.ok(total);
            } catch (DataAccessException | NumberFormatException ex) {
                LoggerFactory.getLogger(getClass()).warn("库存预警缓存不可用，直接查询库存");
            }
        }
        return Result.ok(count());
    }

    private long count() {
        return db.queryForObject("SELECT COUNT(*) FROM erp_stock WHERE qty=reserved",Long.class);
    }
}
