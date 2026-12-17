package com.smarterp;

import com.smarterp.erp.Inventory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class InventoryTests {
    @Autowired Inventory erp;
    @Autowired JdbcTemplate db;
    @Autowired com.smarterp.erp.Orders orders;

    @Test
    void batchIsAtomic() {
        setup("MULTI");
        erp.save("skus","OTHER","Other",false);
        var lines=java.util.List.of(new com.smarterp.erp.Orders.Line("MULTI",5,BigDecimal.ONE),
                new com.smarterp.erp.Orders.Line("OTHER",2,BigDecimal.TEN));
        orders.submit(new com.smarterp.erp.Orders.Batch("P7","BUY","MULTI","MULTI",lines),"1");
        orders.review("P7",true,"1");
        assertThrows(ResponseStatusException.class,()->orders.review("P7",false,"1"));
        erp.execute("P7-1","IN7",5,"1");
        assertThrows(ResponseStatusException.class,()->orders.submit(
                new com.smarterp.erp.Orders.Batch("S7","SALE","MULTI","MULTI",lines),"1"));
        assertEquals(0L,db.queryForObject("SELECT SUM(reserved) FROM erp_stock WHERE wh='MULTI'",Long.class));
    }
    @Autowired com.smarterp.erp.Planning planning;

    @Test
    void planAndBuild() {
        setup("RAM");
        erp.execute("RAM","DELIVERY",80,"1");
        erp.execute("RAM","CLOSE",0,"1");
        for (String code : new String[]{"PC","BOX","WIRE"}) erp.save("skus",code,code,false);
        erp.order("PBOX","BUY","RAM","BOX","RAM",10,BigDecimal.ONE,"1");
        erp.execute("PBOX","DELBOX",10,"1");
        planning.edit("PC","BOX",1);
        planning.edit("BOX","RAM",2);
        assertThrows(ResponseStatusException.class,()->planning.edit("RAM","PC",1));
        assertEquals(100,planning.plan("RAM","PC",100).get(2).net());
        erp.order("EXTRA","BUY","RAM","RAM","RAM",20,BigDecimal.ONE,"1");
        assertEquals(80,planning.plan("RAM","PC",100).get(2).net());
        planning.edit("BOX","WIRE",1);
        assertThrows(ResponseStatusException.class,()->planning.build("WO1","RAM","BOX",5,"1"));
        assertEquals(80L,db.queryForObject("SELECT qty FROM erp_stock WHERE wh='RAM' AND sku='RAM'",Long.class));
        planning.edit("BOX","WIRE",0);
        planning.build("WO1","RAM","BOX",5,"1");
        planning.build("WO1","RAM","BOX",5,"1");
        assertEquals(70L,db.queryForObject("SELECT qty FROM erp_stock WHERE wh='RAM' AND sku='RAM'",Long.class));
    }

    void setup(String key) {
        erp.save("warehouses",key,key,false);
        erp.save("skus",key,key,false);
        erp.save("partners",key,key,false);
        erp.order(key,"BUY",key,key,key,100,BigDecimal.TEN,"1");
    }

    @Test
    void partialDeliveryAndCancellation() {
        setup("PO1");
        erp.execute("PO1","IN1",60,"1");
        erp.execute("PO1","IN1",60,"1");
        assertThrows(ResponseStatusException.class,()->erp.execute("PO1","IN1",70,"1"));
        assertThrows(ResponseStatusException.class,()->erp.execute("PO1","IN2",41,"1"));
        erp.execute("PO1","IN3",40,"1");
        assertEquals(2,db.queryForObject("select count(*) from erp_movement where wh='PO1'",Integer.class));
        erp.order("S1","SALE","PO1","PO1","PO1",90,BigDecimal.TEN,"1");
        assertThrows(ResponseStatusException.class,()->erp.order("S2","SALE","PO1","PO1","PO1",11,BigDecimal.TEN,"1"));
        erp.execute("S1","SHIP1",30,"1");
        erp.execute("S1","CANCEL1",0,"1");
        assertEquals(70L,db.queryForObject("select qty from erp_stock where wh='PO1' and reserved=0",Long.class));
        assertEquals(0,db.queryForObject("select count(*) from erp_orders where doc='S2'",Integer.class));
    }

    @Test
    void onlyOneHundredOutOfTwoHundredSalesCanReserve() throws Exception {
        setup("HOT");
        erp.execute("HOT","HOTIN",100,"1");
        var pool = Executors.newFixedThreadPool(16);
        try {
            var jobs = new java.util.ArrayList<Future<Integer>>();
            for (int i=0;i<200;i++) {
                String doc = "HOTSALE"+i;
                jobs.add(pool.submit(()->{
                    try {
                        erp.order(doc,"SALE","HOT","HOT","HOT",1,BigDecimal.ONE,"1");
                        return 1;
                    } catch(ResponseStatusException e) {
                        assertEquals(409,e.getStatusCode().value());
                        return 0;
                    }
                }));
            }
            int sold = 0;
            for (var job: jobs) sold += job.get(20,TimeUnit.SECONDS);
            assertEquals(100,sold);
            assertEquals(100L,db.queryForObject("SELECT reserved FROM erp_stock WHERE wh='HOT'",Long.class));
            assertEquals(100,db.queryForObject("SELECT COUNT(*) FROM erp_event WHERE ref LIKE 'HOTSALE%'",Integer.class));
        } finally {pool.shutdownNow();}
    }

    @Test
    void raceToReceive() throws Exception {
        setup("RACE");
        erp.execute("RACE","FIRST",60,"1");
        var gate = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> job = () -> {
                int i = gate.await(5,TimeUnit.SECONDS);
                try { erp.execute("RACE","R"+i,40,"1"); return 1; }
                catch (ResponseStatusException ex) { return 0; }
            };
            var a = pool.submit(job);
            var b = pool.submit(job);
            assertEquals(1,a.get(10,TimeUnit.SECONDS)+b.get(10,TimeUnit.SECONDS));
            assertEquals(100L,db.queryForObject("select qty from erp_stock where wh='RACE'",Long.class));
        } finally { pool.shutdownNow(); }
    }
}
