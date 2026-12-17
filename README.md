# SmartERP · 制造业进销存与生产计划系统

个人 Java 实践项目。以电脑组装厂为例，从销售订单出发，计算缺料、采购入库、生产领料，最后完成交货与对账。

**当前阶段**　需求设计，尚无可运行程序。详见[迭代计划与验收用例](docs/roadmap.md)。

## 开发约定

计划使用 Java 17、Spring Boot 3、Maven、MySQL 8 和 Vue 3。采用模块化单体架构，前后端共用一个 Git 仓库。

| 计划目录 | 用途 |
| --- | --- |
| backend/ | Java 服务、数据库迁移与测试 |
| frontend/ | Vue 管理后台 |
| docs/ | 业务规则、设计记录和测试报告 |
| deploy/ | Docker Compose 与示例配置 |

随功能开发创建相应目录。仅提交脱敏样例，密码和令牌放在本地环境变量中。

## 业务参考

- [jshERP](https://github.com/jishenghua/jshERP) 的进销存单据流程
- [iDempiere](https://github.com/idempiere/idempiere) 的物料清单与采购匹配模型
