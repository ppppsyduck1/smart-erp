package com.smarterp.controller;

import com.smarterp.common.Result;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PurchaseController {

    public record Calculation(String productName, int price, int quantity, long totalAmount) {}

    @GetMapping("/purchase/calculate")
    public Result<Calculation> calculate(
            @RequestParam("productName") String productName,
            @RequestParam("price") int price,
            @RequestParam("quantity") int quantity) {

        // 1. 判断商品名称是否为空
        if (productName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "商品名称不能为空");
        }

        // 2. 判断单价是否合法
        if (price <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "商品单价必须大于0");
        }

        // 3. 判断采购数量是否合法
        if (quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "采购数量必须大于0");
        }

        // 4. 计算采购总金额
        long totalAmount = (long) price * quantity;

        // 5. 返回采购信息
        return Result.ok(new Calculation(productName.strip(), price, quantity, totalAmount));
    }
}
