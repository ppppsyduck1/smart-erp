package com.smarterp.erp;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

import static com.smarterp.erp.Inventory.*;

@Service
@Transactional
public class Planning {
    private final JdbcTemplate db;
    private final Inventory stock;

    public Planning(JdbcTemplate db, Inventory stock) {
        this.db = db;
        this.stock = stock;
    }

    public record Need(String sku,long gross,long available,long incoming,long safety,long net,long suggested,String action) {}

    private Map<String,Map<String,Long>> graph() {
        Map<String,Map<String,Long>> edges = new TreeMap<>();
        db.query("SELECT * FROM erp_bom ORDER BY parent_code,component", rs -> {
            edges.computeIfAbsent(rs.getString("parent_code"), k -> new TreeMap<>())
                    .put(rs.getString("component"),rs.getLong("units"));
        });
        return edges;
    }

    // Parent before component: shared components consume their stock once.
    private List<String> sort(Map<String,Map<String,Long>> graph) {
        Map<String,Integer> degree = new TreeMap<>();
        graph.forEach((parent, children) -> {
            degree.putIfAbsent(parent,0);
            children.keySet().forEach(child -> degree.merge(child,1,Integer::sum));
        });
        List<String> order = new ArrayList<>();
        degree.forEach((key,n) -> { if (n == 0) order.add(key); });
        for (int i=0; i<order.size(); i++) {
            for (String child : graph.getOrDefault(order.get(i),Map.of()).keySet())
                if (degree.merge(child,-1,Integer::sum) == 0) order.add(child);
        }
        require(order.size() == degree.size(),"物料清单存在循环引用");
        return order;
    }

    public void edit(String parent, String child, long units) {
        // Serialize graph edits so two concurrent edges cannot form a cycle.
        db.update("UPDATE erp_bom_revision SET revision=revision+1 WHERE id=1");
        db.update("DELETE FROM erp_bom WHERE parent_code=? AND component=?",code(parent),code(child));
        if (units > 0) {
            db.update("INSERT INTO erp_bom VALUES (?,?,?)",parent,child,units);
            sort(graph());
        }
    }

    public List<Need> plan(String wh, String sku, long quantity) {
        require(quantity > 0,"需求必须为正数");
        require(!db.queryForList("SELECT code FROM erp_warehouse WHERE code=?",code(wh)).isEmpty(),"仓库不存在");
        require(!db.queryForList("SELECT code FROM erp_sku WHERE code=?",code(sku)).isEmpty(),"商品不存在");
        var edges = graph();
        edges.putIfAbsent(sku,Map.of());
        Map<String,Long> balance = new HashMap<>(), incoming = new HashMap<>(), demand = new HashMap<>();
        db.query("SELECT sku,qty-reserved FROM erp_stock WHERE wh=?", rs -> {
            balance.put(rs.getString(1),rs.getLong(2));
        },wh);
        db.query("SELECT sku,SUM(qty-done) FROM erp_orders WHERE kind='BUY' AND state IN ('OPEN','PARTIAL') AND wh=? GROUP BY sku",
                rs -> { incoming.put(rs.getString(1),rs.getLong(2)); },wh);
        db.query("SELECT sku,SUM(qty-done) FROM erp_job WHERE state='RUNNING' AND wh=? GROUP BY sku",
                rs -> { incoming.merge(rs.getString(1),rs.getLong(2),Math::addExact); },wh);
        Map<String,Long> safety=new HashMap<>(),lot=new HashMap<>();
        db.query("SELECT code,safety_qty,lot_size FROM erp_sku",rs->{
            safety.put(rs.getString(1),rs.getLong(2));
            lot.put(rs.getString(1),rs.getLong(3));
        });
        demand.put(sku,quantity);
        List<Need> result = new ArrayList<>();
        for (String key : sort(edges)) {
            if (!demand.containsKey(key)) continue;
            long gross = demand.get(key), available = balance.getOrDefault(key,0L), transit = incoming.getOrDefault(key,0L);
            long minimum=safety.get(key),multiple=lot.get(key);
            long net = Math.max(0, Math.max(0,Math.addExact(gross,minimum)-available)-transit);
            long suggested=net==0?0:Math.multiplyExact((net-1)/multiple+1,multiple);
            var children = edges.getOrDefault(key,Map.of());
            result.add(new Need(key,gross,available,transit,minimum,net,suggested,net == 0 ? "OK" : children.isEmpty() ? "BUY" : "MAKE"));
            if (net > 0) children.forEach((child,n) ->
                    demand.merge(child,Math.multiplyExact(suggested,n),Math::addExact));
        }
        return result;
    }

    public void build(String ref, String wh, String sku, long qty, String actor) {
        stock.lockWarehouse(wh);
        stock.ensureStock(wh,sku);
        if (!stock.event(ref,sku,"BUILD",qty,actor)) {
            require(!db.queryForList("SELECT id FROM erp_movement WHERE ref=? AND wh=?",ref,wh).isEmpty(),"工单仓库不一致");
            return;
        }
        var children = graph().get(sku);
        require(children != null,"请先维护物料清单");
        children.forEach((child,n) -> stock.move(ref,wh,child,-Math.multiplyExact(n,qty),0));
        stock.move(ref,wh,sku,qty,0);
    }
}
