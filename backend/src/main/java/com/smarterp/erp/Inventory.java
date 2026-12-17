package com.smarterp.erp;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.*;

@Service
@Transactional
public class Inventory {
    private final JdbcTemplate db;

    public Inventory(JdbcTemplate db) { this.db = db; }

    static void require(boolean ok, String message) {
        if (!ok) throw new ResponseStatusException(CONFLICT, message);
    }

    static String code(String s) {
        if (s == null || !s.matches("[A-Z0-9_-]{1,32}"))
            throw new ResponseStatusException(BAD_REQUEST, "编码请使用 1～32 位大写字母、数字、下划线或短横线");
        return s;
    }

    private String table(String type) {
        return switch (type) {
            case "warehouses" -> "erp_warehouse";
            case "skus" -> "erp_sku";
            case "partners" -> "erp_partner";
            default -> throw new ResponseStatusException(NOT_FOUND, "资料类型无效");
        };
    }

    public List<Map<String,Object>> catalog(String type) {
        if ("skus".equals(type)) return db.queryForList("SELECT * FROM erp_sku ORDER BY code");
        if ("partners".equals(type)) return db.queryForList("SELECT * FROM erp_partner ORDER BY code");
        return db.queryForList("SELECT code,name FROM " + table(type) + " ORDER BY code");
    }

    public void save(String type, String id, String name, boolean edit) {
        String table = table(type);
        if (edit) {
            require(db.update("UPDATE " + table + " SET name=? WHERE code=?", name.strip(), code(id)) == 1, "编码不存在");
        } else {
            db.update("INSERT INTO " + table + "(code,name) VALUES (?,?)", code(id), name.strip());
        }
    }

    public void delete(String type, String id) {
        require(db.update("DELETE FROM " + table(type) + " WHERE code=?", code(id)) == 1, "编码不存在");
    }

    void lockWarehouse(String wh) {
        require(!db.queryForList("SELECT code FROM erp_warehouse WHERE code=? FOR UPDATE", code(wh)).isEmpty(), "仓库不存在");
    }

    void ensureStock(String wh, String sku) {
        require(!db.queryForList("SELECT code FROM erp_sku WHERE code=?", code(sku)).isEmpty(), "商品不存在");
        if (db.queryForList("SELECT qty FROM erp_stock WHERE wh=? AND sku=? FOR UPDATE", wh,sku).isEmpty())
            db.update("INSERT INTO erp_stock(wh,sku) VALUES (?,?)", wh,sku);
    }

    void move(String ref, String wh, String sku, long delta, long reserved) {
        int changed = db.update("""
            UPDATE erp_stock SET qty=qty+?, reserved=reserved+?
            WHERE wh=? AND sku=? AND qty+? >= reserved+? AND reserved+? >= 0
            """, delta,reserved,wh,sku,delta,reserved,reserved);
        require(changed == 1, "可用库存不足或预占数量有误");
        db.update("INSERT INTO erp_movement(ref,wh,sku,delta,lock_delta) VALUES (?,?,?,?,?)",
                ref,wh,sku,delta,reserved);
    }

    boolean event(String ref, String doc, String action, long qty, String actor) {
        var match = db.queryForList("SELECT * FROM erp_event WHERE ref=? FOR UPDATE", code(ref));
        if (!match.isEmpty()) {
            var old = match.get(0);
            require(doc.equals(old.get("doc")) && action.equals(old.get("action_type"))
                    && qty == ((Number) old.get("amount")).longValue(), "流水号已用于其他操作");
            return false;
        }
        db.update("INSERT INTO erp_event(ref,doc,action_type,amount,actor) VALUES (?,?,?,?,?)",ref,doc,action,qty,actor);
        return true;
    }

    public void order(String doc, String kind, String wh, String sku, String partner, long qty, BigDecimal price, String actor) {
        if ("SALE".equals(kind)) {
            // Reserve before inserting the order so concurrent sales don't upgrade FK read locks.
            db.update("INSERT INTO erp_event(ref,doc,action_type,amount,actor) VALUES (?,?,'RESERVE',?,?)",
                    code(doc),doc,qty,actor);
            move(doc,code(wh),code(sku),0,qty);
        } else {
            lockWarehouse(wh);
            ensureStock(wh, sku);
        }
        require(!db.queryForList("SELECT code FROM erp_partner WHERE code=?",code(partner)).isEmpty(),"往来单位不存在");
        db.update("INSERT INTO erp_orders(doc,kind,wh,sku,partner,qty,price,state) VALUES (?,?,?,?,?,?,?,?)",
                code(doc),kind,wh,sku,partner,qty,price,"OPEN");
    }

    public void execute(String doc, String ref, long amount, String actor) {
        var rows = db.queryForList("SELECT * FROM erp_orders WHERE doc=? FOR UPDATE",code(doc));
        require(!rows.isEmpty(),"订单不存在");
        var row = rows.get(0);
        require(!List.of("PENDING","REJECTED").contains(row.get("state")), "采购单尚未批准");
        boolean sale = "SALE".equals(row.get("kind"));
        boolean cancel = amount == 0;
        String action = cancel ? "CANCEL" : sale ? "SHIP" : "RECEIVE";
        if (!event(ref,doc,action,amount,actor)) return;
        long remaining = ((Number) row.get("qty")).longValue() - ((Number) row.get("done")).longValue();
        require(remaining > 0 && List.of("OPEN","PARTIAL").contains(row.get("state")), "单据未通过审批或已结束");
        require(amount <= remaining, "超出剩余数量 " + remaining);
        if (sale || !cancel)
            move(ref,(String)row.get("wh"),(String)row.get("sku"),sale ? -amount : amount,sale ? (cancel ? -remaining : -amount) : 0);
        String state = cancel ? "CANCELLED" : amount == remaining ? "DONE" : "PARTIAL";
        db.update("UPDATE erp_orders SET done=done+?,state=? WHERE doc=?",amount,state,doc);
    }

    public List<Map<String,Object>> report(String view) {
        return db.queryForList(switch (view) {
            case "orders" -> "SELECT *,done*price AS settled_value FROM erp_orders ORDER BY doc";
            case "stock" -> "SELECT *,qty-reserved AS available FROM erp_stock ORDER BY wh,sku";
            case "history" -> """
                SELECT e.*,m.wh,m.sku,m.delta,m.lock_delta FROM erp_event e
                LEFT JOIN erp_movement m ON e.ref=m.ref ORDER BY e.created_at DESC,m.id DESC LIMIT 200
                """;
            default -> throw new ResponseStatusException(NOT_FOUND,"未知报表");
        });
    }
}
