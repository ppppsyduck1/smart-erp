package com.smarterp.erp;

import com.smarterp.common.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import static com.smarterp.erp.Inventory.*;

@RestController
@RequestMapping("/api/erp")
@PreAuthorize("hasAuthority('warehouse:write')")
public class Settlement {
    private final JdbcTemplate db;
    public Settlement(JdbcTemplate db) { this.db=db; }

    public record Payment(String ref,String doc,@NotNull @Positive @Digits(integer=22,fraction=2) BigDecimal amount) {}

    @PostMapping("/payments")
    @Transactional
    public Result<String> post(@RequestBody @Valid Payment p, Principal actor) {
        var orders=db.queryForList("SELECT done*price AS actual FROM erp_orders WHERE doc=? FOR UPDATE",code(p.doc));
        require(!orders.isEmpty(),"未知订单明细");
        var prior=db.queryForList("SELECT doc,amount FROM erp_payment WHERE ref=?",code(p.ref));
        if(!prior.isEmpty()) {
            var old=prior.get(0);
            require(p.doc.equals(old.get("doc")) && p.amount.compareTo((BigDecimal)old.get("amount"))==0,
                    "收付款流水号已用于其他操作");
            return Result.ok(p.ref);
        }
        BigDecimal paid=db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM erp_payment WHERE doc=?",BigDecimal.class,p.doc);
        BigDecimal due=((BigDecimal)orders.get(0).get("actual")).subtract(paid);
        require(p.amount.compareTo(due)<=0,"超过待核销金额 "+due.toPlainString());
        db.update("INSERT INTO erp_payment(ref,doc,amount,actor) VALUES(?,?,?,?)",p.ref,p.doc,p.amount,actor.getName());
        return Result.ok(p.ref);
    }

    @GetMapping("/payments")
    public Result<List<Map<String,Object>>> payments() {
        return Result.ok(db.queryForList("""
            SELECT p.ref,p.doc,o.kind,o.partner,p.amount,p.actor,p.created_at
            FROM erp_payment p JOIN erp_orders o ON p.doc=o.doc ORDER BY p.created_at DESC,p.ref
            """));
    }

    @GetMapping("/balances")
    public Result<List<Map<String,Object>>> balances() {
        return Result.ok(db.queryForList("SELECT * FROM erp_balance ORDER BY partner,doc"));
    }

    @GetMapping("/summary")
    public Result<List<Map<String,Object>>> summary() {
        return Result.ok(db.queryForList("""
                SELECT kind,partner,SUM(actual) AS actual,SUM(paid) AS paid,SUM(outstanding) AS outstanding
                FROM erp_balance GROUP BY kind,partner ORDER BY kind,partner
                """));
    }
}
