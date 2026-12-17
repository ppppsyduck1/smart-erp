# SmartERP · 制造业进销存与生产计划系统

个人 Java 实践项目。以电脑组装厂为例，从销售订单出发，计算缺料、采购入库、生产领料，最后完成交货与对账。

**v1.0.0 · 本地演示版**　包含账号管理、进销存、物料需求、生产组装和发票核对。详见[部署、验收与面试演示](docs/release-1.0.md)。

## 密码与会话

登录后从「修改密码」输入当前密码和新密码。新密码至少 12 个字符且不超过 72 个 UTF-8 字节。忘记员工密码时管理员可在「人员权限」重置。管理员之间不能相互重置。修改或重置后账号的密码版本递增，旧令牌在下次访问时失效。初始密码配置不会重置已有账号。

## 库存和异步通知

默认模式只需要 MySQL。库存预占使用带数量条件的单行更新，库存、订单和流水同事务提交。工作台的缺货统计按仓库和物料组合计数，仅包含已建立库存行且可用量为零的组合。

可选的 messaging 配置将缺货统计缓存至 Redis。使用 Docker Compose 时，在项目根目录的 PowerShell 中执行以下命令。首次运行设置两个独立的本地密码，保留以便重启后复用。

```powershell
$env:ERP_REDIS_PASSWORD = (Get-Credential -UserName default -Message 'Redis 密码').GetNetworkCredential().Password
$env:ERP_MQ_PASSWORD = (Get-Credential -UserName erp -Message 'RabbitMQ 密码').GetNetworkCredential().Password
docker compose -f deploy/compose.yaml up -d
$env:SPRING_PROFILES_ACTIVE = 'messaging'
```

在同一终端按下文启动后端。库存流水兼作待发消息表，每 3 秒处理至多 100 条。仅在 RabbitMQ 确认并成功路由后标记已发送。消费端重复删除缓存不会重复扣库存。失败消息重试后转入 smarterp.stock.changed.dead，缓存最长保留 30 秒。默认模式下历史流水会在首次启用消息配置时补发。库存写入始终以 MySQL 为准。

## 十分钟演示

1. 使用 admin 登录[工作台](http://127.0.0.1:8082/)。新建仓库 WH01、物料 RAM16 和 PC、往来单位 VEN01。
2. 在采购与销售中创建采购单 PO001，向 VEN01 采购 RAM16 共 100 件，单价 100。先点「通过整单」，再点击收货，输入 95，流水号 IN001。
3. 在发票核对中登记发票 FP01，开票 100 件，单价 100。页面应显示金额差 500。回到采购单，以 IN002 收余下 5 件，差异变为 0。
4. 在物料清单中维护 PC 每台用 RAM16 两件。计算 60 台 PC 的需求，应显示还需采购 20 件 RAM16。
5. 在生产工单中创建 WO01，产品 PC，数量 10。开工预占物料，然后分两次完工 6 台、4 台，三次操作分别填入唯一流水号。此时剩余 RAM16 共 80 件，PC 共 10 台。
6. 新建销售单 SO001，销售 8 台 PC。发货 3 台，再取消余量。检查 PC 实存和可用均为 7，预占为 0。

7. 在收付款核销中登记采购付款 6000 元和 4000 元，使用不同流水号。经营报表应显示该笔采购待付 0 元。

采购和销售每单可添加 1～50 种物料。采购整单批准后按行收货，每行可登记一张发票和多次收付款。计划按单仓汇总在途采购及已开工余量，未按交货日排程。演示会写入所在数据库，请使用独立练习库。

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

Flyway 在启动时执行 V1 至 V9 迁移。打开 [健康检查](http://127.0.0.1:8082/actuator/health)，应返回 `{"status":"UP"}`。根路径提供登录页面。按 Ctrl+C 停止服务。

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
