package com.smarterp.erp;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;
import static com.smarterp.erp.Inventory.*;

@Service
@Transactional
public class Orders {
    public record Line(String sku,@Positive @Max(1000000000) long qty,
                       @NotNull @Positive @Digits(integer=12,fraction=2) BigDecimal price) {}
    public record Batch(String doc,@NotNull @Pattern(regexp="BUY|SALE") String kind,
                        String wh,String partner,@NotEmpty @Size(max=50) List<@Valid @NotNull Line> lines) {}
    public record Supplier(@NotNull @Size(max=80) String contact,@Min(0) @Max(3650) int leadDays,
                           @NotNull Boolean enabled) {}
    private final JdbcTemplate db;
    private final Inventory stock;

    public Orders(JdbcTemplate db, Inventory stock) {
        this.db = db;
        this.stock = stock;
    }

    public void supplier(String partner, Supplier profile) {
        require(db.update("UPDATE erp_partner SET contact=?,lead_days=?,enabled=? WHERE code=?",
                profile.contact.strip(),profile.leadDays,profile.enabled,code(partner))==1,"单位不存在");
    }

    public void submit(Batch order,String actor) {
        String batch = code(order.doc);
        boolean purchase = "BUY".equals(order.kind);
        require(order.lines.size()==1 || batch.length()<=29,"多行单号最多 29 位");
        require(!db.queryForList("SELECT code FROM erp_partner WHERE code=? AND enabled=TRUE",
                code(order.partner)).isEmpty(),"往来单位不存在或已停用");
        db.update("INSERT INTO erp_order_header(batch,submitted_by,decision) VALUES (?,?,?)",
                batch,actor,purchase?"PENDING":"APPROVED");
        var unique = new HashSet<String>();
        for (var line:order.lines) require(unique.add(code(line.sku)),"请合并重复物料");
        // Acquire stock locks in consistent SKU order, retaining the original line numbers.
        var sorted = new ArrayList<>(order.lines);
        sorted.sort(Comparator.comparing(Line::sku));
        for (var line:sorted) {
            String doc = sorted.size()==1 ? batch : batch+"-"+(order.lines.indexOf(line)+1);
            stock.order(doc,order.kind,order.wh,line.sku,order.partner,line.qty,line.price,actor);
            db.update("UPDATE erp_orders SET batch=?,state=? WHERE doc=?",batch,purchase?"PENDING":"OPEN",doc);
        }
    }

    public void review(String batch,boolean approve,String actor) {
        require(db.update("""
                UPDATE erp_order_header SET decision=?,reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP
                WHERE batch=? AND decision='PENDING'
                """,approve?"APPROVED":"REJECTED",actor,code(batch))==1,"单据不存在或已经审批");
        require(db.update("UPDATE erp_orders SET state=? WHERE batch=? AND state='PENDING'",
                approve?"OPEN":"REJECTED",batch)>0,"没有待审核明细");
    }
}
