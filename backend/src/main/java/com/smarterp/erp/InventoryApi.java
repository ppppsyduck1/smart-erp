package com.smarterp.erp;

import com.smarterp.common.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/erp")
@PreAuthorize("hasAuthority('warehouse:write')")
public class InventoryApi {
    private final Inventory inventory;

    private final Orders orders;
    public InventoryApi(Inventory inventory, Orders orders) { this.inventory = inventory; this.orders = orders; }

    @PutMapping("/partners/{code}")
    public Result<Void> supplier(@PathVariable String code,@Valid @RequestBody Orders.Supplier data) {
        orders.supplier(code,data);
        return Result.ok(null);
    }

    @PostMapping("/batches")
    public Result<Void> submit(@Valid @RequestBody Orders.Batch batch,Principal actor) {
        orders.submit(batch,actor.getName());
        return Result.ok(null);
    }

    @PostMapping("/batches/{batch}/{decision:approve|reject}")
    public Result<Void> review(@PathVariable String batch,@PathVariable String decision,Principal actor) {
        orders.review(batch,"approve".equals(decision),actor.getName());
        return Result.ok(null);
    }

    public record Item(@NotBlank String code, @NotBlank @Size(max=100) String name) {}
    public record Order(String doc, @NotNull @Pattern(regexp="SALE|BUY") String kind,
                        String wh, String sku, String partner, @Positive @Max(1000000000) long qty,
                        @NotNull @Positive @Digits(integer=12,fraction=2) BigDecimal price) {}
    public record Posting(String ref, @Positive long qty) {}

    @GetMapping("/catalog/{type}")
    @PreAuthorize("hasAuthority('warehouse:read')")
    public Result<List<Map<String,Object>>> catalog(@PathVariable String type) {
        return Result.ok(inventory.catalog(type));
    }

    @PostMapping("/catalog/{type}")
    public Result<Void> create(@PathVariable String type, @Valid @RequestBody Item item) {
        inventory.save(type,item.code,item.name,false);
        return Result.ok(null);
    }

    @PutMapping("/catalog/{type}")
    public Result<Void> edit(@PathVariable String type, @Valid @RequestBody Item item) {
        inventory.save(type,item.code,item.name,true);
        return Result.ok(null);
    }

    @DeleteMapping("/catalog/{type}/{code}")
    public Result<Void> delete(@PathVariable String type, @PathVariable String code) {
        inventory.delete(type,code);
        return Result.ok(null);
    }

    @PostMapping("/orders")
    public Result<Void> order(@Valid @RequestBody Order o, Principal actor) {
        orders.submit(new Orders.Batch(o.doc,o.kind,o.wh,o.partner,
                List.of(new Orders.Line(o.sku,o.qty,o.price))), actor.getName());
        return Result.ok(null);
    }

    @PostMapping("/orders/{doc}/post")
    public Result<String> post(@PathVariable String doc, @Valid @RequestBody Posting p, Principal actor) {
        inventory.execute(doc,p.ref,p.qty,actor.getName());
        return Result.ok(p.ref);
    }

    @PostMapping("/orders/{doc}/cancel/{ref}")
    public Result<String> cancel(@PathVariable String doc, @PathVariable String ref, Principal actor) {
        inventory.execute(doc,ref,0,actor.getName());
        return Result.ok(ref);
    }

    @GetMapping("/reports/{view}")
    @PreAuthorize("hasAuthority('warehouse:read')")
    public Result<List<Map<String,Object>>> report(@PathVariable String view) {
        return Result.ok(inventory.report(view));
    }
}
