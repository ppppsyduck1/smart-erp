package com.smarterp.erp;

import com.smarterp.common.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/erp")
@PreAuthorize("hasAuthority('warehouse:write')")
public class PlanningApi {
    private final Planning planning;
    private final JdbcTemplate db;

    public PlanningApi(Planning planning, JdbcTemplate db) {
        this.planning = planning;
        this.db = db;
    }

    public record Material(String parent, String child, @NotNull @PositiveOrZero @Max(1000000) Long units) {}
    public record Build(String ref, String wh, String sku, @Positive @Max(1000000000) long qty) {}
    public record Invoice(String invoice, String doc, @Positive long billed,
                          @NotNull @Positive @Digits(integer=12,fraction=2) BigDecimal price) {}

    @PutMapping("/bom")
    public Result<Void> edit(@RequestBody @Valid Material line) {
        planning.edit(line.parent,line.child,line.units);
        return Result.ok(null);
    }

    @GetMapping("/bom")
    @PreAuthorize("hasAuthority('warehouse:read')")
    public Result<List<Map<String,Object>>> bom() {
        return Result.ok(db.queryForList("SELECT * FROM erp_bom ORDER BY parent_code,component"));
    }

    @GetMapping("/plan")
    @PreAuthorize("hasAuthority('warehouse:read')")
    public Result<List<Planning.Need>> plan(@RequestParam String wh, @RequestParam String sku, @RequestParam long qty) {
        return Result.ok(planning.plan(wh,sku,qty));
    }

    @PostMapping("/build")
    public Result<Void> build(@RequestBody @Valid Build job, Principal actor) {
        planning.build(job.ref,job.wh,job.sku,job.qty,actor.getName());
        return Result.ok(null);
    }

    @PostMapping("/invoices")
    public Result<Void> invoice(@RequestBody @Valid Invoice bill) {
        Inventory.require(db.update("""
                INSERT INTO erp_invoice(invoice,doc,billed,price)
                SELECT ?,doc,?,? FROM erp_orders WHERE doc=? AND done>0
                """, Inventory.code(bill.invoice),bill.billed,bill.price,Inventory.code(bill.doc))==1,
                "请先收货或发货");
        return Result.ok(null);
    }

    @GetMapping("/reconciliation")
    public Result<List<Map<String,Object>>> compare() {
        return Result.ok(db.queryForList("""
            SELECT o.doc,o.kind,o.partner,o.qty,o.done,o.price,i.invoice,i.billed,i.price AS invoice_price,
                   o.done*o.price AS actual, i.billed*i.price-o.done*o.price AS difference,
                   CASE WHEN i.invoice IS NULL THEN 'PENDING'
                        WHEN i.billed<>o.done OR i.price<>o.price THEN 'MISMATCH'
                        WHEN o.qty<>o.done THEN 'PARTIAL' ELSE 'MATCH' END AS result
            FROM erp_orders o LEFT JOIN erp_invoice i ON o.doc=i.doc WHERE o.done>0 ORDER BY o.doc
            """));
    }
}
