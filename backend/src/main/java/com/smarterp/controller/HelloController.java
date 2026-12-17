package com.smarterp.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello() {
        return "欢迎使用SmartERP企业管理系统";
    }

    @GetMapping("/version")
    public String version() {
        return "v1.0.0";
    }

    @GetMapping("/author")
    public String author() {
        return "pppsydu3k";
    }

    @GetMapping("/welcome")
    public String welcome(
            @RequestParam(value = "name", defaultValue = "访客")
            String name) {

        return "你好，" + name + "，欢迎使用SmartERP系统！";
    }

    @GetMapping("/calculate")
    public String calculate(
            @RequestParam("price") int price,
            @RequestParam("quantity") int quantity) {

        int total = price * quantity;

        return "采购总金额：" + total + "元";
    }

    @GetMapping("/product/{id}")
    public String getProduct(@PathVariable("id") Long id) {

        return "正在查询编号为" + id + "的商品";
    }


}