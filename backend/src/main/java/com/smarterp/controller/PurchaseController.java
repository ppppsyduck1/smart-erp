package com.smarterp.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PurchaseController {

    @GetMapping("/purchase/calculate")
    public String calculate(
            @RequestParam("productName") String productName,
            @RequestParam("price") int price,
            @RequestParam("quantity") int quantity) {

        // 1. 判断商品名称是否为空
        if (productName == null || productName.trim().isEmpty()) {
            return "提示：商品名称不能为空";
        }

        // 2. 判断单价是否合法
        if (price <= 0) {
            return "提示：商品单价必须大于0";
        }

        // 3. 判断采购数量是否合法
        if (quantity <= 0) {
            return "提示：采购数量必须大于0";
        }

        // 4. 计算采购总金额
        long totalAmount = (long) price * quantity;

        // 5. 返回采购信息
        return "采购商品：" + productName.trim()
                + "，单价：" + price
                + "，数量：" + quantity
                + "，采购总金额：" + totalAmount;
    }
}