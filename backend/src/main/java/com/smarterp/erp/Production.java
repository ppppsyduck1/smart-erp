package com.smarterp.erp;

import com.smarterp.common.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import static com.smarterp.erp.Inventory.*;

@RestController
@RequestMapping("/api/erp")
@PreAuthorize("hasAuthority('warehouse:write')")
@Transactional
public class Production {
    private final Inventory stock;
    private final JdbcTemplate db;

    public Production(Inventory stock,JdbcTemplate db) {
        this.stock=stock;
        this.db=db;
    }

    public record Policy(@PositiveOrZero @Max(1000000000) long safety,@Positive @Max(1000000000) long lot) {}
    public record Job(String job,String wh,String sku,@Positive @Max(1000000000) long qty) {}
    public record Action(String ref,@NotNull @PositiveOrZero Long qty) {}

    @PutMapping("/policy/{sku}")
    public Result<Void> policy(@PathVariable String sku,@RequestBody @Valid Policy p) {
        require(db.update("UPDATE erp_sku SET safety_qty=?,lot_size=? WHERE code=?",p.safety,p.lot,code(sku))==1,"未知物料");
        return Result.ok(null);
    }

    @PostMapping("/jobs")
    public Result<Void> create(@RequestBody @Valid Job j) {
        stock.lockWarehouse(j.wh);
        stock.ensureStock(j.wh,j.sku);
        db.update("INSERT INTO erp_job(job,wh,sku,qty,state) VALUES (?,?,?,?,'PLANNED')",code(j.job),j.wh,j.sku,j.qty);
        require(db.update("""
                INSERT INTO erp_job_part(job,component,units)
                SELECT ?,component,units FROM erp_bom WHERE parent_code=?
                """,j.job,j.sku)>0,"产品尚未维护 BOM");
        return Result.ok(null);
    }

    @GetMapping("/jobs")
    public Result<List<Map<String,Object>>> list() {
        return Result.ok(db.queryForList("SELECT * FROM erp_job ORDER BY job"));
    }

    @GetMapping("/shortages")
    public Result<List<Map<String,Object>>> shortages() {
        return Result.ok(db.queryForList("""
            SELECT j.job,j.wh,p.component,p.units,(j.qty-j.done)*p.units AS remaining_need,
              COALESCE(s.qty-s.reserved,0) AS available,
              CASE WHEN j.state='PLANNED'
              THEN GREATEST(0,(j.qty-j.done)*p.units-COALESCE(s.qty-s.reserved,0)) ELSE 0 END AS shortage
            FROM erp_job j JOIN erp_job_part p ON p.job=j.job
            LEFT JOIN erp_stock s ON s.wh=j.wh AND s.sku=p.component
            WHERE j.state IN ('PLANNED','RUNNING') ORDER BY j.job,p.component
            """));
    }

    @PostMapping("/jobs/{job}/{action:start|finish|cancel}")
    public Result<Void> change(@PathVariable String job,@PathVariable String action,
                               @RequestBody @Valid Action request,Principal actor) {
        var jobs=db.queryForList("SELECT * FROM erp_job WHERE job=? FOR UPDATE",code(job));
        require(!jobs.isEmpty(),"未知工单");
        var j=jobs.get(0);
        long remaining=((Number)j.get("qty")).longValue()-((Number)j.get("done")).longValue();
        boolean start=action.equals("start"), finish=action.equals("finish");
        boolean planned="PLANNED".equals(j.get("state"));
        require(finish ? request.qty>0 : request.qty==0,"仅完工时需要填写正数量");
        if (!stock.event(request.ref,job,"WO_"+action,request.qty,actor.getName())) return Result.ok(null);
        require(start ? planned : "RUNNING".equals(j.get("state")) || (!finish && planned),"工单状态不允许此操作");
        require(request.qty<=remaining,"超过剩余工单数量");
        String wh=(String)j.get("wh");
        if (start || !planned) {
            for (var part:db.queryForList("SELECT * FROM erp_job_part WHERE job=? ORDER BY component",job)) {
                long n=Math.multiplyExact(((Number)part.get("units")).longValue(),finish?request.qty:remaining);
                stock.move(request.ref,wh,(String)part.get("component"),finish?-n:0,start?n:-n);
            }
        }
        if (finish) stock.move(request.ref,wh,(String)j.get("sku"),request.qty,0);
        String state=start?"RUNNING":!finish?"CANCELLED":request.qty==remaining?"DONE":"RUNNING";
        db.update("UPDATE erp_job SET state=?,done=done+? WHERE job=?",state,request.qty,job);
        return Result.ok(null);
    }
}
