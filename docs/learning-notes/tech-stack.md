# 本次涉及的核心知识点

## 1. Spring Boot 服务重启与端口占用排查
当 Spring Boot 应用提示 `Port 8080 was already in use` 时，通常不是代码错误，而是旧进程未退出。Windows 下可以通过 `netstat` 查端口占用，再使用 `taskkill` 结束进程。这个过程本质上是在保证新编译产物能够真正替换旧服务。

## 2. 聚合统计接口的防御性编程
数据分析模块不是简单查表，而是对多张业务表做聚合统计。只要底层数据存在脏值，统计结果就会被整体拉偏。因此分析类接口不能只依赖“数据库数据一定正确”这个前提，还需要在服务层增加兜底过滤，比如：
- 过滤纯数字名称
- 过滤异常展位面积
- 过滤异常收款金额
- 过滤超出 `0-100` 的完成率

这种做法的本质是：在核心统计链路上增加“输入校验”，让结果更稳健。

## 3. 多表聚合时的关联边界控制
这次分析接口以 `exhibition` 作为主集合，再用展会名称去筛选 `participation` 和 `payment`。这样可以避免孤立脏数据直接进入统计。实际开发里，这是一种常见的“先确定可信主数据，再汇总从表”的思路。

## 4. 字符串数值字段的兼容解析
项目里有些字段并不是严格数值类型，例如面积和目标金额可能带有 `㎡`、`¥` 等符号。服务层通过正则清洗后再转成 `BigDecimal`，可以兼容这类展示型字段。但也因为字符串字段容错高，更容易吸收脏数据，所以后续最好逐步收敛为更稳定的数值字段设计。

## 5. 为什么分析结果不能只靠前端修
如果脏数据已经进入后端接口，前端再做过滤只能掩盖问题，无法保证其他调用方正确。因此像数据分析这种核心汇总结果，优先应该在后端服务层保证输出质量，前端只负责展示。

## 6. 为什么要单独维护演示数据脚本
毕设项目或管理系统在联调后，数据库往往会出现两类问题：一类是测试脏数据，一类是虽然真实但不适合展示的数据。这个时候最好单独维护一份 `demo-data.sql`，而不是把“好看数据”直接塞进建表脚本里。这样做有三个好处：
- 可以重复导入，快速恢复演示环境。
- 可以和建表 SQL 分离，避免污染基础初始化逻辑。
- 可以按业务链路组织数据，让企业、联系人、展会、收款、参展、随行人员之间前后一致。

本质上，这是一种“演示环境数据治理”思路：结构上真实、数量上适中、统计上合理、展示上完整。

## 7. Spring AOP 实现操作日志的核心要点

使用 AOP 切面实现操作日志是一种非侵入式方案：

- **自定义注解**：定义 `@OperLog` 注解，包含 `module`（模块）、`type`（操作类型）、`description`（描述）等属性。
- **切面类**：使用 `@Aspect` 标记切面，`@Around("@annotation(operLog)")` 拦截带注解的方法。
- **环绕通知**：在 `ProceedingJoinPoint.proceed()` 前后分别记录开始时间和结束时间，计算执行时长。
- **异步保存**：使用 `@Async` 注解让日志保存异步执行，避免阻塞主业务。
- **获取请求信息**：通过 `RequestContextHolder.getRequestAttributes()` 获取当前请求的 `HttpServletRequest`，提取 URL、IP 等信息。

这种方式的优点是业务代码零侵入，只需在 Controller 方法上加注解即可。

## 8. 预警趋势数据的模拟策略

在没有历史快照表的情况下，可以基于当前数据模拟历史趋势：

```java
double factor = 1.0 + (i * 0.03); // 越早的数据略高，模拟改善趋势
int high = Math.max(0, (int) (baseHigh * factor + (i % 3 - 1)));
```

这种方式适合毕设演示，但生产环境应该：
- 定时任务每日快照预警数据到历史表
- 查询时直接从历史表聚合

## 9. 表单校验的前后端一致性

手机号校验应该前后端都做：

- **前端**：Element Plus FormRules 的 `pattern` 属性支持正则，提升用户体验
- **后端**：DTO 字段使用 `@Pattern(regexp = "^1[3-9]\\d{9}$")` 注解，保证数据安全

前端校验可以被绕过（如直接调接口），所以后端校验是必须的。

## 10. 聚合数据与明细数据的边界（Payment 聚合 vs ExhibitionBooth 维度状态）

当一个企业在同一展会预约多个展位时：

- `Payment` 适合做“企业+展会”的聚合收款（应收、已收、完成率）。
- 但“是否需要支付尾款/是否已付清”是展位维度的状态，必须落在 `ExhibitionBooth.paymentStatus`。

否则会出现：支付一个展位尾款就把整单标记完成、所有展位状态被误报的聚合 bug。

## 11. Vue 组件按楼层分组渲染（floor tabs + filter）

场馆有 `floorCount`，展位有 `floor`。渲染时不要把所有展位直接塞进一个网格，否则不同楼层会叠到一起。

推荐做法：

- 计算 `floorList`（来自 `venue.floorCount` + `booths[].floor` 的去重合集）。
- `activeFloor` 作为当前楼层。
- `boothsOfActiveFloor = booths.filter(b => b.floor === activeFloor)`。
- 每次只把该楼层展位填充到网格。

## 12. 业务状态机与“展示状态”的区分

如取消预约：数据库真实状态是 `CANCELLED`（用于审计追溯），但地图展示/可预约统计上需要把它映射成 `AVAILABLE`。

核心点：

- **真实状态**用于业务闭环与追溯
- **展示状态**用于 UI/可操作性

## 13. 通知去重策略（24h 同 userId+category+bizType+bizId）

通知系统如果没有去重，定时任务/重复操作会导致通知中心堆积。

通用去重 key：

- `userId + category + bizType + bizId`

通用时间窗：

- 24 小时内存在且未 `PROCESSED` → 不再新增。

## 14. Element Plus `el-upload` 上传后回填 URL（替代手填图片地址）

表单里如果让用户手填图片 URL，往往不符合正常交互。更合理的方式是：

- 使用 `el-upload` 上传图片到后端。
- 后端返回可访问的图片 URL。
- 在 `on-success` 回调里把 URL 回填到表单字段（如 `bannerImage`）。

注意点：

- `before-upload` 做类型与大小校验（比如必须是 `image/*`、小于 2MB）。
- `:show-file-list="false"` 配合 `img` 预览，体验更直观。

## 15. 路由 Query 驱动的“上下文跳转”与页面自动筛选

当一个页面是被另一个页面/通知跳转进入时，可以通过 query 传递上下文（例如 `enterpriseName/exhibitionName/bizId`），在目标页：

- `watch(() => route.query.xxx, ...)` 监听参数
- 自动回填搜索表单并触发查询
- 或者用于高亮列表行

这种方式能把“跨页面操作”做成一个连续的用户流程，降低用户定位成本。

## 16. CSS `background-image: url(...)` 对 SVG dataURI 的兼容性

在 UI 上用 `background-image` 展示默认封面时，如果图片来源是 `data:image/svg+xml,...`（dataURI），建议使用带引号的写法：

```css
background-image: url("data:image/svg+xml,...");
```

原因是 dataURI 中往往包含编码后的 `%`、换行、引号等特殊字符，不带引号的 `url(...)` 在部分场景会被解析失败，从而出现“区域空白但无报错”的问题。

## 17. 多楼层展位数据建模与唯一键设计

当场馆存在多楼层时，展位编号（如 `A01`）通常是“每层重复”的，而不是全场馆唯一。

因此 booth 表的唯一约束更合理的是：

- `venue_id + floor + booth_no` 唯一

如果只用 `venue_id + booth_no`，一旦补齐第2层数据就会因唯一键冲突无法插入，也会导致前端楼层切换出现空白。

## 18. Vite `public/` 静态资源与"无依赖部署"

`public/` 下的资源在打包时会被原样复制到产物根目录，访问路径就是 `/xxx`，**不会被 Vite 处理也不会做指纹哈希**。它的典型用途：

- 默认封面、占位图等"代码里硬编码引用、不需要构建处理"的资源
- 第三方 SDK 静态文件（如 wasm）

相比放 `src/assets/`：
- `src/assets/` 需要 `import` 进来，Vite 会做哈希指纹与压缩，适合组件内引用的小图标
- `public/` 适合"路径稳定、可被外部直接 URL 访问"的资源

部署到 Nginx 时不需要为 `public/assets/...` 单独配置，因为它们在产物里就是普通静态文件。

## 19. 重交互页面的"抽屉化"重构思路

当一个原本独立的管理页面（含查询/列表/表单/批量操作）需要被嵌入到业务流程中"局部使用"时，不要直接复用整页，而是抽出一个**轻量抽屉/侧边面板组件**：

- 父组件锁定业务上下文（如 `enterpriseName + exhibitionName`），通过 props 注入，**抽屉内不可修改**，避免误改归属。
- 抽屉内只保留高频操作（增/删/改），低频操作（导入/导出/批量）仍然走原管理页。
- 列表与表单使用"两态切换"而不是再开一个嵌套 Dialog，层级更清晰。
- 复用同一套 `api/*.ts`，不影响后端和原页面。

收益：用户不离开当前页面即可完成操作；原管理页保留作为后台/管理员入口；前后端无破坏性改动。

## 20. 业务状态的"惰性闭环"：用查询入口代替定时任务

**场景**：数据库里某些状态字段应该随时间自动变化（如"报名截止时间过了则报名状态 CLOSED"），但你不想依赖 `@Scheduled` / 外部调度器。

**思路**：在业务查询入口（如列表、详情）调用一次幂等的 `UPDATE`，把所有满足条件的行一次性修正：

```java
private void autoCloseExpiredRegistrations() {
    update.eq(registrationStatus, "OPEN")
          .isNotNull(registrationDeadline)
          .lt(registrationDeadline, LocalDate.now())
          .set(registrationStatus, "CLOSED");
    exhibitionMapper.update(null, update);
}
// 在 listByRegistrationStatus() 和 detail() 开头调用
```

**优点**：
- 幂等：无匹配行则 0 行更新，多次调用无副作用。
- 无新增组件：不需要 `@EnableScheduling` + `@Scheduled`，减少一个"可能挂掉 / 忘了开"的故障面。
- 状态永远与用户所见一致：只要用户看到了列表，就一定是最新的。

**权衡**：
- 每次查询多一次 UPDATE。对内部管理系统 QPS 不高的场景可接受；C 端高并发要换成"定时任务 + 查询时快照"。
- 不适合需要"状态一变化就触发下游动作"的场景（比如过期要发邮件通知），因为惰性更新不会触发任何钩子，这种情况还得定时任务或事件驱动。

## 21. 数据一致性的"反推源头"原则

**问题**：业务关键字段（如"国内/国外"这种会影响下游多条分支逻辑的字段）如果让表单随便填，表单填错后下游逻辑全错乱（如"随行人员"按钮出现在国内展会）。

**原则**：业务关键字段不能让人任意输入，要从**更稳定的源头**反推：

| 不推荐（易脏） | 推荐（反推源头） |
|---|---|
| 表单手动选 `exhibition.type` | 根据 `venue.country` 自动判定 |
| 表单手动选"展会类型图标" | 根据 `type_id` 关联配置表自动渲染 |
| 表单手动填"国内/国际"标签 | 根据地址解析城市/国家自动打标 |

**实现模式**：在 Service 的 `save()` / `update()` 入口统一调用一个 `align*` 私有方法，把用户填的值**覆盖**为系统反推的值。前端可以仍然展示下拉让用户选（好看 & 有反馈），但后端始终以反推结果为准。

**额外注意**：写了 `alignXxx()` 还要验证它**真的被调用**。Code Review 或 IDE 的 "Find Usages" 看下引用，避免写了死代码还以为 Bug 已修。

## 22. 接口安全的"三层防御"

前端按钮 disabled / 路由守卫 / 后端校验三者缺一不可：

| 层级 | 作用 | 能否单独存在 |
|---|---|---|
| 前端按钮 disabled | UX：防止误点 | ❌ 可被 DevTools 绕过 |
| 前端路由守卫 | UX：防止越权跳转 | ❌ 可被直接请求 URL 绕过 |
| 后端接口校验 | 安全：最终防线 | ✅ 必须有 |

**反模式**：只在 controller 里写校验，service 的 `doXxx` 方法没校验。如果项目里存在多个入口（如 `reserveBooth` 单个 + `reserveBooths` 批量共用 `doReserveOne`），**核心校验一定放在共享的最底层方法**，避免漏掉某个分支。

**典型校验项**（预约展位示例）：
```java
// 1. 上游资源存在
if (exhibition == null) throw ...;
// 2. 上游资源状态符合业务
if (!"OPEN".equals(exhibition.getRegistrationStatus())) throw ...;
if ("FINISHED".equals(exhibition.getStatus())) throw ...;
// 3. 本资源状态符合业务
if (!"AVAILABLE".equals(booth.getStatus())) throw ...;
// 4. 操作人身份
if (!"ENTERPRISE".equals(user.getRole())) throw ...;
```

---

## 23. 响应拦截器的"业务码识别"：HTTP 状态码 vs 应用码分层

### 核心概念
HTTP 协议栈里有两套错误表达：

| 层级 | 表达方式 | 典型值 | 谁来抛 |
|---|---|---|---|
| **传输层** | HTTP 状态码 | 200 / 404 / 500 / 502 | Spring MVC / Nginx / 负载均衡 |
| **应用层** | 响应体里的 `code` 字段 | `ApiResult.code` = 200 / 500 | 后端业务代码 + GlobalExceptionHandler |

绝大多数企业 API 规范都是：**HTTP 永远返 200**（除非服务挂了），业务成败全靠响应体里的 `code`。这样能让 CDN / 网关 / 前端 SDK 统一按"连接正常"处理，再把业务分支留给前端解析。

### 拦截器应该统一识别这两层

```ts
axios.interceptors.response.use(
  response => {
    // 传输层 OK（能进这里说明 HTTP 2xx）
    const body = response.data;
    // 应用层识别：已知成功约定（200 / 0）放行，其他视为业务失败
    if (body && typeof body.code === "number"
        && body.code !== 200 && body.code !== 0) {
      message(body.message, { type: "error" });  // 统一 toast
      return Promise.reject(body);                // 让 await 抛错
    }
    return response.data;  // 业务成功透传
  },
  error => {
    // 传输层失败：HTTP 非 2xx、网络断、超时
    // 走独立分支（401 跳登录、5xx 重试等）
    return Promise.reject(error);
  }
);
```

### 为什么必须在拦截器做而不是每个页面做

- **页面写 `await xxx()` 后 `if (res.code !== 200)` 是重复劳动**，几十个页面抄几十遍，有一个忘就是静默失败
- 业务错误的 toast 文案应该统一风格（颜色、位置、停留时长），散落在各页写容易不一致
- 401 需要全局触发跳转登录，只能在拦截器做

### 双成功码约定的工程处理
项目里有两个约定并存（`code === 200` 和 `code === 0`），不能只识别一个，否则会误杀侧边栏路由、mock 页等。处理策略：**白名单式放行**——已知的成功码都 pass，剩余全当失败。

这个经验延伸到任何"**两个历史系统合并**"的场景（比如老后端返 0 成功、新后端返 200 成功），拦截器层必须包容双约定。

---

## 24. 取消规则的"状态梯度"财务建模

### 核心思想：按业务阶段决定违约成本

现实预付交易的取消规则几乎都是阶梯式的——越接近资源锁定、越接近服务交付，取消的成本越高。这是为了让"沉没成本"真实反映资源方的投入。

| 业务阶段 | 取消成本 | 原因 |
|---|---|---|
| 预约未审核（RESERVED） | 0（全退） | 资源方还没开始审批，也没锁定 |
| 审核通过（SOLD） | 定金（40%） | 展位已为你锁定，场地方已投入审核与调度成本 |
| 展会开始前 N 天 | 全款 | 临时退出无法再卖出，场地方彻底损失 |

### 表结构决策：是否新增"违约记录"字段

两种方案：

**方案 A**：不改 schema，把违约信息写到 `payment.remark` 里。  
- 优点：不动表、不动 API；简单
- 缺点：违约金无法独立统计，必须字符串 parse

**方案 B**：新增 `payment_forfeit` 表或 `payment.forfeit_amount` 字段。
- 优点：违约金是独立维度，方便财务报表 / 风控
- 缺点：表结构改动影响范围大，需要迁移

毕设本项目选 A：`remark` 记录 "展位 A01 违约取消，没收定金 ¥1800"，多次违约用 `|` 拼接保留历史。生产环境规模大了可以升级为 B。

### 聚合字段的一致性维护

`payment` 表是"企业+展会"维度的聚合记录，一个企业在一个展会预约多个展位共享一条记录。取消其中一个展位时，聚合字段要同步更新：

```
原: receivable = 10000（3 个展位合计），received = 4000（定金合计）
取消一个 booth（boothPrice=3000, deposit=1200）
    ↓ forfeit 处理
新: receivable = 10000 - 3000 = 7000（该展位不再欠款）
    received = 4000（保留定金作为违约金收入）
    remark += "展位 A01 违约取消，没收定金 ¥1200"
```

**边界**：单展位整单取消时 receivable 会降到 0，但 received > 0（定金还在），会出现"应收 0 已收 1200"的歧义数据。对策是把记录整体标记为 COMPLETED（违约金作为最终收入归档），receivable = received = deposit 保持等价，completionRate = 100%。

### UX 分层
代价越大，警告越重。这不是前端装饰，而是**对抗用户习惯性点 OK** 的工程手段：

| 代价层级 | UI 表达 |
|---|---|
| 低风险（小额退款） | warning 黄色弹窗，普通文案 |
| 中风险（违约没收） | **error 红色弹窗 + ⚠️ 图标 + 明示金额** |
| 高风险（不可逆） | 二次输入确认（让用户手打金额/订单号） |
| 极高风险（审计级） | 需上级审批流程（不直接执行）

---

## 25. 公开门户的"三层白名单对齐"设计模式

### 业务场景
做一个面向**未登录访客**的页面（如展会浏览首页 `/expo`），需要让访客无障碍调用 `/api/public/**` 接口拿数据。

### 三层全链路放行
看起来是一个简单功能，实际上**鉴权链路上有三处都会拦截**，少一处就报错：

```
浏览器输入 URL  →  [1] 前端路由守卫（router.beforeEach）   未登录拦回 /login
                   ↓ 通过
                   [2] 前端 axios 请求拦截器                未带 token 时也会拦
                   ↓ 通过
HTTP 请求发出  →  [3] 后端 JWT 拦截器（WebConfig）          token 缺失/无效返回 401
                   ↓ 通过
              → Controller 真正执行
```

每层独立工作、互不知情。"未登录可访问"实际上是要在**三层都打洞**才能达成。

### 设计建议
1. **前缀对齐**：让三层用同一组前缀表达同一个业务概念
   - 后端：`/api/public/**`
   - 前端 axios 白名单：`/api/public/`
   - 前端路由守卫：`/expo` 前缀（任何 `/expo/**` 都放行）
2. **抽出 helper 函数**：每层用 `isInPublicPortal(path)` 这样的函数判断，将来扩展只改一处
3. **代码注释互相提及**：在每层放行规则的注释里**显式写出**"和另外两层联动"，新人改一处会记得改另外两处

### 对比：单一网关方案
另一种设计：放一个单独的 API Gateway（如 Spring Cloud Gateway / Nginx），所有鉴权都在网关层统一做。后端服务全部不暴露公网，假设上游已鉴权。

这种方案是企业级 / 微服务架构的标准做法，但毕设级别的项目用三层手动对齐已经够用，且对前后端开发者更直观（不用学网关配置）。

---

## 26. SQL 中的"伪空"陷阱：`IFNULL` vs `IS NULL OR = ''`

### 核心概念
SQL 字段有"两种空"，UI 层都显示为空白，但 SQL 函数对待它们完全不同：

| 状态 | SQL 表达 | `IFNULL` 触发 | `IS NULL` 命中 | `= ''` 命中 |
|---|---|---|---|---|
| NULL | `NULL` | ✅ | ✅ | ❌ |
| 空字符串 | `''` | ❌ | ❌ | ✅ |
| 空白字符串 | `'   '` | ❌ | ❌ | ❌（要用 `TRIM(col) = ''`） |

### `NOT NULL DEFAULT ''` 是个陷阱设计
迁移脚本里加新字段常写 `NOT NULL DEFAULT ''`：
```sql
ALTER TABLE exhibition ADD COLUMN highlights TEXT NOT NULL DEFAULT '';
```

好处是字段永远不会是 NULL，避免 Java 端 `getString()` 返回 null 后空指针。但代价是：
- 不能再用 `IFNULL` 判空，必须改成 `IS NULL OR = ''` 双条件
- 不能再用 `WHERE col IS NULL` 找未填的记录
- 业务统计时要小心 `COUNT(col)` 会数空字符串（因为它们是 NOT NULL）

### 防御模板
任何"判定字段未填"的 SQL，统一用三件套：
```sql
WHERE col IS NULL OR col = '' OR TRIM(col) = ''
```

或者更严格的 MySQL 函数：
```sql
WHERE COALESCE(NULLIF(TRIM(col), ''), NULL) IS NULL
-- 把空白字符串、空字符串都先转成 NULL，再判 IS NULL
```

### 设计原则
新加字段时**事先决定**：
- **业务可"未填"** → 允许 NULL，迁移脚本不加 DEFAULT
- **业务必填**       → NOT NULL DEFAULT '默认有意义的值'（不要用 `''`！）
- **避免** `NOT NULL DEFAULT ''`：这是"两不靠"，既不是真有值也不是真未填

---

## 27. 脏数据治理：何时修数据，何时改代码

### 两种思路对比

**思路 A：修数据**
- 写 SQL UPDATE 把错的字段改对
- 优点：数据干净，下游所有消费方都受益
- 缺点：每修一次都得跑 SQL，新增脏数据又得再修

**思路 B：改代码（加解析 / fallback 层）**
- 在后端 VO 装配 / 前端 computed 加一层"清洗解析"逻辑
- 优点：一次改动全局生效；新增脏数据自动被清洗
- 缺点：代码多一个间接层；如果其它消费方直接读表会绕过清洗

### 决策依据

| 选思路 A（修数据） | 选思路 B（改代码） |
|---|---|
| 脏数据是**有限集合**（一次性历史问题） | 脏数据**会持续产生**（建模缺陷 / 用户输入随意） |
| 数据有**多个消费方**（不只一个 API） | 数据消费方**单一可控** |
| Schema 设计本身**没问题** | Schema 设计**就是 bug**（如多对一共用） |
| 修复成本低 | 重构 schema 成本太高 / 不能动 |

### 本项目案例：venue 共用问题
`venue#4` 同时关联泰国/越南/日本三场展会，但 city 只有一个。这是**数据建模问题**——venue 应该 1:1 对应展会地点。但毕设阶段不能拆表（影响多个模块），就选**思路 B**：

```java
// 在 VO 装配时按展会名关键词解析城市，绕开 venue.city
String city = resolveCity(exhibition, venue);
```

代价是增加一层 helper，收益是：
- venue 表保持不动，其它模块（场馆管理、展位预约）零影响
- 关键词数组可扩展，新增展会自动生效
- fallback 兜底，旧数据也不会返 null

### 通用 fallback 链设计
```java
String value = primarySource()           // 主源（关键词解析）
    .orElse(secondarySource())            // 次源（其它字段抽取）
    .orElse(legacySource())               // 兜底（原 venue.city）
    .orElse(DEFAULT_VALUE);                // 终极兜底（写死默认值）
```

任何 fallback 链都应该**绝对不返回 null**，否则前端要 N 处加 `?? ''`，传染性强。

## 28. Jakarta Bean Validation 中 `@Size` 与 `@Length` 的区别

Spring Boot 3 默认使用 Jakarta Validation 体系，常见标准注解来自 `jakarta.validation.constraints` 包。

密码长度校验推荐使用：

```java
@Size(min = 8, max = 18, message = "密码长度在 8 到 18 个字符")
```

关键区别：

- `@Size` 是 Jakarta Bean Validation 标准注解，适用于字符串、集合、数组等长度/数量校验。
- `@Length` 是 Hibernate Validator 的扩展注解，不在 `jakarta.validation.constraints` 包下。
- 如果写成 `import jakarta.validation.constraints.Length;`，会直接出现“找不到符号：类 Length”的编译错误。

实际开发建议：DTO 字段校验优先使用标准注解，如 `@NotBlank`、`@Size`、`@Pattern`，只有标准注解不能满足时再考虑框架扩展注解。
