# SmartERP · 制造业进销存与生产计划系统

个人 Java 实践项目。以电脑组装厂为例，从销售订单出发，计算缺料、采购入库、生产领料，最后完成交货与对账。

**v0.5.0 · 本地演示版**　包含角色权限、基础资料、分批收货、销售预占、库存流水、物料需求、组装和发票核对。详见[验收用例与后续计划](docs/roadmap.md)。

## 十分钟演示

1. 使用 admin 登录[工作台](http://127.0.0.1:8082/)。新建仓库 WH01、物料 RAM16 和 PC、往来单位 VEN01。
2. 在采购与销售中创建采购单 PO001，向 VEN01 采购 RAM16 共 100 件，单价 100。点击收货，输入 95，流水号 IN001。
3. 在发票核对中登记发票 FP01，开票 100 件，单价 100。页面应显示金额差 500。回到采购单，以 IN002 收余下 5 件，差异变为 0。
4. 在物料清单中维护 PC 每台用 RAM16 两件。计算 60 台 PC 的需求，应显示还需采购 20 件 RAM16。
5. 在生产组装中以 WO01 完工 10 台 PC。此时剩余 RAM16 共 80 件，PC 共 10 台。
6. 新建销售单 SO001，销售 8 台 PC。发货 3 台，再取消余量。检查 PC 实存和可用均为 7，预占为 0。

本版约定每单一种物料、一张发票，按整数数量计量。采购订单创建即生效，未设置审批流。计划按单仓汇总全部在途量，未按交货日排程。组装按一层清单直接领料完工。发票差异用于核对，未实现收付款核销。演示会写入所在数据库，请使用独立练习库。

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

在 backend 目录运行以下命令。默认连接 127.0.0.1:3306 上的 smart_erp 数据库，可通过 ERP_DB_URL、ERP_DB_USER 和 ERP_PORT 覆盖连接地址、用户名与 HTTP 端口。首次启动需要设置管理员密码，至少 12 个字符且不超过 72 个 UTF-8 字节。重复启动不会覆盖现有密码。

```powershell
$env:ERP_DB_PASSWORD = (Get-Credential -UserName smart_erp -Message '输入数据库密码').GetNetworkCredential().Password
$env:ERP_ADMIN_PASSWORD = (Get-Credential -UserName admin -Message '设置初始管理员密码').GetNetworkCredential().Password
.\mvnw.cmd spring-boot:run
```

Flyway 在启动时执行 V1 至 V4 迁移。打开 [健康检查](http://127.0.0.1:8082/actuator/health)，应返回 `{"status":"UP"}`。根路径提供登录页面。按 Ctrl+C 停止服务。

## 验证登录和权限

另开 PowerShell 窗口运行下列命令。访问令牌有效期一小时，服务重启后需要重新登录。请勿将密码或令牌提交至仓库。

```powershell
$api = 'http://127.0.0.1:8082/api'
$cred = Get-Credential -UserName admin -Message '输入管理员密码'
$body = @{ username='admin'; password=$cred.GetNetworkCredential().Password } | ConvertTo-Json
$login = Invoke-RestMethod "$api/auth/login" -Method Post -ContentType 'application/json; charset=utf-8' -Body $body
$headers = @{ Authorization = "Bearer $($login.data.token)" }
Invoke-RestMethod "$api/auth/me" -Headers $headers | ConvertTo-Json -Depth 5
```

| 接口 | 权限和参数 |
| --- | --- |
| POST /api/auth/login | 传入 username 和 password，返回 data.token |
| GET /api/auth/me | 登录后查看当前用户及权限 |
| GET /api/users | 管理员查看账号 |
| POST /api/users | 管理员传入 username、password 创建普通员工，用户名为 3～40 个英文字母、数字或下划线 |
| PUT /api/users/{id}/role | 管理员传入 `{"role":"ADMIN"}` 或 `{"role":"STAFF"}`，初始管理员不可降级 |

员工有 warehouse:read，管理员另有 warehouse:write 和 user:manage。每次请求重新查询权限。新增仓库接口时，在读写方法上分别使用 `@PreAuthorize("hasAuthority('warehouse:read')")` 和 `@PreAuthorize("hasAuthority('warehouse:write')")`，并为越权请求编写 403 测试。

练习接口保留公开访问，例如 [采购金额计算](http://127.0.0.1:8082/purchase/calculate?productName=Mouse&price=50&quantity=10)。业务接口返回 code、message、data。参数错误返回 400，未认证返回 401，权限不足返回 403，重复数据返回 409。健康检查沿用 Actuator 的标准格式。

## 开发约定

使用 Java 17、Spring Boot 3、Maven、MySQL 8。静态工作台与后端一起打包，无需 Node 服务。

| 目录规划 | 用途 |
| --- | --- |
| backend/ | Java 服务、数据库迁移与测试 |
| backend/src/main/resources/static/ | 浏览器工作台 |
| docs/ | 业务规则、设计记录和测试报告 |

随功能开发创建相应目录。仅提交脱敏样例，密码和令牌放在本地环境变量中。

## 业务参考

- [jshERP](https://github.com/jishenghua/jshERP) 的进销存单据流程
- [iDempiere](https://github.com/idempiere/idempiere) 的物料清单与采购匹配模型
