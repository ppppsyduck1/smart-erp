# SmartERP · 制造业进销存与生产计划系统

个人 Java 实践项目。以电脑组装厂为例，从销售订单出发，计算缺料、采购入库、生产领料，最后完成交货与对账。

**v0.2.0**　后端已支持 Spring Security 登录、JWT、角色权限、MyBatis-Plus 和统一 JSON 响应。下一步是仓库管理，见[迭代计划与验收用例](docs/roadmap.md)。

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

Flyway 在启动时创建仓库表及用户、角色、权限表。打开 [健康检查](http://127.0.0.1:8082/actuator/health)，应返回 `{"status":"UP"}`。当前仅提供本机后端服务，根路径没有页面。按 Ctrl+C 停止服务。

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
