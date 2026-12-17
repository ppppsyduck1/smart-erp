# SmartERP · 制造业进销存与生产计划系统

个人 Java 实践项目。以电脑组装厂为例，从销售订单出发，计算缺料、采购入库、生产领料，最后完成交货与对账。

**v0.1.0**　后端启动、数据库连接和健康检查。下一步见[迭代计划与验收用例](docs/roadmap.md)。

## 在 Windows 上运行

使用 JDK 17 或 21。在项目根目录打开 PowerShell。若未设置 JAVA_HOME，可先执行 `$env:JAVA_HOME = '你的 JDK 安装目录'`。

### 运行测试

第一次运行需要联网下载 Maven 和依赖。测试使用独立的 H2 内存库，无需安装 MySQL。

```powershell
cd backend
.\mvnw.cmd clean verify
```

### 连接 MySQL 8

使用专用空库和仅有该库权限的开发账号。可在 MySQL 管理客户端执行以下语句，将占位密码替换为本地随机密码。

```sql
CREATE DATABASE smart_erp CHARACTER SET utf8mb4;
CREATE USER 'smart_erp'@'127.0.0.1' IDENTIFIED BY '替换为本地密码';
GRANT ALL ON smart_erp.* TO 'smart_erp'@'127.0.0.1';
```

在 backend 目录运行以下命令。默认连接 127.0.0.1:3306 上的 smart_erp 数据库，可通过 ERP_DB_URL、ERP_DB_USER 和 ERP_PORT 覆盖连接地址、用户名与 HTTP 端口。

```powershell
$env:ERP_DB_PASSWORD = (Get-Credential -UserName smart_erp -Message '输入数据库密码').GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```

启动时 Flyway 自动创建迁移历史表和仓库表 erp_warehouse。打开 [健康检查](http://127.0.0.1:8080/actuator/health)，应返回 `{"status":"UP"}`。当前仅提供后端服务，根路径没有页面。按 Ctrl+C 停止服务，关闭终端清除本次会话的密码变量。

## 开发约定

计划使用 Java 17、Spring Boot 3、Maven、MySQL 8 和 Vue 3。采用模块化单体架构，前后端共用一个 Git 仓库。

| 目录规划 | 用途 |
| --- | --- |
| backend/ | Java 服务、数据库迁移与测试 |
| frontend/ | Vue 管理后台 |
| docs/ | 业务规则、设计记录和测试报告 |
| deploy/ | Docker Compose 与示例配置 |

随功能开发创建相应目录。仅提交脱敏样例，密码和令牌放在本地环境变量中。

## 业务参考

- [jshERP](https://github.com/jishenghua/jshERP) 的进销存单据流程
- [iDempiere](https://github.com/idempiere/idempiere) 的物料清单与采购匹配模型
