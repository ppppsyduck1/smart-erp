<div align="center">
  <h1>SmartERP</h1>
  <p>面向制造业的 Java ERP 工作台，管理采购、库存、生产与收付款。</p>

[![Java](https://img.shields.io/badge/Java-17-24506b?style=flat-square)](backend/pom.xml)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3-087e72?style=flat-square)](backend/src/main/java/com/smarterp/SmartErpApplication.java)
[![MySQL](https://img.shields.io/badge/MySQL-8-24506b?style=flat-square)](backend/src/main/resources/db/migration)
[![Flyway](https://img.shields.io/badge/Flyway-SQL-087e72?style=flat-square)](backend/src/main/resources/db/migration)

[快速开始](docs/guide.md) · [十分钟演示](docs/guide.md#十分钟演示) · [部署与验收](docs/release-1.0.md)

</div>

## 组装 60 台电脑，还缺什么？

每台电脑需要 2 条内存，仓库里有 100 条可用。选好仓库和产品，输入生产数量，点击 **计算需求**。

系统逐层展开物料清单，核对库存、在途采购和在制数量。下图中，处理器、主板、电源和硬盘都够用，**只需再采购 20 条内存**。

![物料需求工作台，显示生产 60 台电脑所需的零件及采购建议](docs/material-plan.png)

## 从采购到交付

- **采购与收货** · 一张订单可以包含多种物料。整单审核后，各行可以分批收货，重复提交同一笔收货不会重复增加库存。
- **生产与领料** · 工单保留创建时的用料清单。开工时预占零件，分批完工时同步扣料、增加成品库存。
- **销售与发货** · 下单时预占成品。客户订购 8 台、已发 3 台，取消余量时只释放剩下的 5 台。
- **对账与核销** · 将订单、实际收发数量和发票放在一起核对。分次收付款后，可按客户或供应商查看未结金额。

## 运行项目

准备 JDK 17 或 21，按[使用指南](docs/guide.md)配置 MySQL 和初始管理员密码。然后在项目根目录用 PowerShell 启动应用。

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

启动后打开[本机工作台](http://127.0.0.1:8082/)。前端随应用一起启动，默认模式只需 MySQL。

## 阅读源码

| 业务问题 | 实现 | 验证 |
| --- | --- | --- |
| 两笔订单同时抢最后一件库存，谁能下单？ | [库存条件更新](backend/src/main/java/com/smarterp/erp/Inventory.java) | [并发预占测试](backend/src/test/java/com/smarterp/InventoryTests.java) |
| 多个子装配件共用零件，如何避免重复抵扣库存？ | [拓扑排序与物料计算](backend/src/main/java/com/smarterp/erp/Planning.java) | [物料计划测试](backend/src/test/java/com/smarterp/InventoryTests.java) |
| 已经付过的款项，如何避免重复核销？ | [收付款流水](backend/src/main/java/com/smarterp/erp/Settlement.java) | [业务验收脚本](tests/acceptance.ps1) |
