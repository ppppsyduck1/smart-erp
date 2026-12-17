package com.smarterp.controller;

import com.smarterp.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public Result<String> hello() {
        return Result.ok("欢迎使用SmartERP企业管理系统");
    }

    @GetMapping("/version")
    public Result<String> version() {
        return Result.ok("SmartERP V0.6.0");
    }

    @GetMapping("/author")
    public Result<String> author() {
        return Result.ok("pppsydu3k");
    }

    @GetMapping("/welcome")
    public Result<String> welcome(
            @RequestParam(value = "name", defaultValue = "访客")
            String name) {

        return Result.ok("你好，" + name + "，欢迎使用SmartERP系统！");
    }

    @GetMapping("/calculate")
    public Result<String> calculate(
            @RequestParam("price") int price,
            @RequestParam("quantity") int quantity) {

        long total = (long) price * quantity;

        return Result.ok("采购总金额：" + total + "元");
    }

    @GetMapping("/product/{id}")
    public Result<String> getProduct(@PathVariable("id") Long id) {

        return Result.ok("正在查询编号为" + id + "的商品");
    }


}
