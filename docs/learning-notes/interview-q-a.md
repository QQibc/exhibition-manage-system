# 模拟面试题

## 1. 为什么数据分析接口要在服务层增加脏数据过滤，而不是只清数据库？

### 参考答案
只清数据库可以解决当前已有问题，但不能防止未来再次插入测试数据或异常数据。分析接口属于聚合型核心接口，一旦被脏数据污染，页面展示、报表统计甚至后续决策都会失真。所以更稳妥的方案是“双保险”：数据库做清理，服务层做防御性过滤。这样即使后续库里再次出现异常值，也不会立刻影响统计结果。

## 2. 多表聚合统计时，如何避免从表脏数据污染最终结果？

### 参考答案
可以先确定一份可信的主数据集合，比如本次以 `exhibition` 表中过滤后的有效展会为主，再让 `payment` 和 `participation` 只统计这些主展会下的数据。同时对金额、面积、完成率等关键字段做边界校验。这样能同时控制“关联范围”和“字段有效性”，避免孤立脏数据直接混入最终聚合结果。

## 3. 如果让你为一个管理系统准备答辩演示数据库，你会怎么设计？

### 参考答案
我会先梳理核心业务链路，再围绕链路组织演示数据，而不是随便插几条记录。比如先准备企业主数据，再补联系人，然后配置不同阶段的展会，接着让收款、参展、随行人员都和这些展会及企业关联起来。这样页面列表、详情、统计分析、状态流转都会互相对应。同时我会控制数据规模，保证既能体现复杂度，又不会因为数据太杂影响演示效果。最后我会把这些数据单独做成 `demo-data.sql`，确保每次答辩前都能一键恢复一致环境。

## 4. 为什么多展位收款不能只靠一条 Payment 状态来驱动每个展位的按钮展示？

### 参考答案
`Payment` 是“企业+展会”的聚合收款记录，适合表达“整单的应收/已收/完成率”。但每个展位是否需要支付尾款、是否已付清，是展位维度的状态。如果用聚合状态去覆盖展位状态，会出现“付清一个展位 → 整单 COMPLETED → 其它展位也显示已付清”的错误。因此需要在 `ExhibitionBooth` 维度维护 `paymentStatus`，前端按钮按展位状态渲染，聚合 Payment 只用于财务总览。

## 5. 取消预约想保留审计记录，但又要让展位重新可预约，你怎么设计？

### 参考答案
可以把取消后的真实业务状态标为 `CANCELLED` 并保留企业信息用于追溯；同时在“展位地图展示”和“可用展位统计”处把 `CANCELLED` 映射为 `AVAILABLE`，让用户可再次预约。这样兼顾审计与可用性。如果需要完整保留每次预约/取消的历史，需要引入预约历史表，把当前状态表与历史表分离。

## 6. 你会如何把“手填图片 URL”改成更符合用户预期的上传交互？

### 参考答案
我会在表单中把图片字段改为 `el-upload`：用户选择图片后上传到后端存储，后端返回可访问的 URL，前端在 `on-success` 回调里把 URL 回填到表单字段并展示预览图。同时在 `before-upload` 做图片类型与大小限制，避免非图片/超大文件上传造成体验与安全问题。

## 7. 为什么跳转页面时用 query 传参并在目标页自动筛选/高亮是一种好实践？

### 参考答案
因为它把跨页面操作串成了连续流程：来源页把业务上下文（如 `bizId`、`enterpriseName`、`exhibitionName`）通过 query 带到目标页；目标页监听 query 后自动填充筛选条件或高亮目标行，用户不需要二次搜索定位。实现上用 `watch(() => route.query.xxx, ...)` 即可，同时要注意参数缺失时做兜底与重置，避免状态污染。

## 8. 为什么默认封面用 SVG dataURI，而不是写死一张线上图片链接？

### 参考答案
SVG dataURI 的优势是“零依赖、可控、可部署”：

- 不依赖外网/CDN，离线或内网部署也能正常显示。
- 不需要额外的静态资源文件与部署路径配置。
- 可以根据业务类型动态生成不同配色与标题，风格统一。

注意在 CSS 里设置 `background-image` 时最好写成 `url("...")`，避免 dataURI 特殊字符导致解析失败。

## 9. 多楼层场馆下 booth 表的唯一键应该怎么设计？

### 参考答案
如果展位编号（如 `A01`）是“每层重复”的，那么唯一性应当包含楼层维度：

- 推荐唯一键：`(venue_id, floor, booth_no)`

如果只用 `(venue_id, booth_no)`，后续补齐第2层展位时会产生唯一键冲突，导致数据无法插入，最终表现为前端楼层切换空白。

## 10. Vite 项目里 `src/assets/` 与 `public/` 的区别？什么时候放哪？

### 参考答案
两者最大的区别在于"是否被 Vite 构建管线处理"：

- **`src/assets/`**：作为模块被 `import` 进来，Vite 会做内容哈希指纹、压缩、按需打入产物，适合组件内部引用的图标/插画等小资源，构建时还能做 tree-shaking 优化。
- **`public/`**：原样复制到产物根目录，访问路径直接就是 `/xxx`，不参与构建。适合"路径必须稳定、外部能直链访问"的资源，比如默认封面、占位图、第三方 SDK 的 wasm 文件等。

如果一个图片在多个组件里都通过硬编码 URL 字符串引用，且不希望路径随 hash 变化、不希望配置 alias，就放 `public/`。

## 11. 你为什么把"随行人员管理"从跳转新页面改成了侧边抽屉？这种重构有什么取舍？

### 参考答案
原本的方案是路由跳转 + query 传上下文，这样确实能复用已有的管理页，但用户每次需要离开当前页面才能完成一次添加随行人员，操作链路长、容易丢上下文。

改成抽屉后：

- **上下文锁定**：抽屉的 `enterpriseName / exhibitionName` 由父组件用 props 注入并不可修改，从根本上避免企业误改归属。
- **职责拆分**：原管理页保留给后台/管理员（带查询、批量、导入导出），抽屉只承担企业自助场景下的高频操作（增删改）。
- **复用 API、不动后端**：抽屉直接复用 `@/api/companion`，没有引入新接口，回退成本低。

取舍方面：抽屉只能展示有限信息，所以批量、导出、跨展会查询这些低频功能仍然在管理页里；如果后续需要也可以在抽屉里加分页和筛选，但要避免把抽屉做成一个"小号管理页"，否则就失去了轻量交互的价值。

## 12. 你怎么排查"代码已经改了，但前端没生效"这种问题？

### 参考答案
我会按这个顺序排查：

1. **先确认改的是不是真在用的文件**：通过路由模块、`grep` 文件路径全工程检索，看目标文件是否真的被 `import` / 被路由注册。Vue/Vite 项目里很容易出现 `index.vue` 与 `xxx/index.vue` 这种相近命名，历史迭代中可能留下孤儿文件。
2. **HMR / 缓存问题**：Ctrl+F5 强刷、关掉浏览器缓存、必要时重启 dev server，看是否构建产物没更新。
3. **`script setup` 编译错误**：模板里出现解析错误时 Vite 有时只在终端报警，页面仍渲染上一次构建的版本，需要看 dev server 日志。
4. **Composition 状态污染**：是否使用了 `keep-alive`，旧组件实例可能没被销毁，需要主动 `onActivated` 重新拉数据。

本次问题就是第 1 点：项目里有两份展会管理页（`exhibition/index.vue` 和 `exhibition/current/index.vue`），路由实际只用 `current` 那份，但我先改的是另一份，导致看起来"代码改了不生效"。后来用 `grep "views/exhibition/index"` 确认前者零引用，直接作为死代码删除。

## 13. 死代码（孤儿文件）有什么危害？怎么系统化地发现和清理？

### 参考答案
**危害**：
- 误导维护者：让人以为是主文件而修改它，浪费时间。
- 增加心智负担：阅读代码时需要在多份相似实现间反复对比。
- 隐性安全/性能风险：如果死代码被 IDE 自动补全意外引入，会重新激活并带来不可控行为。
- 包体积虽然 Tree-Shaking 大多能剪掉，但维护期心智成本不会被工具消除。

**系统化清理方式**：
- 手工：`grep` 文件路径与导出符号在全工程出现的次数。
- 工具：`unimported`、`knip`、`ts-prune` 等可以批量列出未被任何地方 import 的模块和未被引用的导出。
- 工程化：在 CI 里跑一次"未引用模块扫描"，把数量作为代码质量指标长期跟踪。

## 14. axios 的请求/响应拦截器一般用来做什么？你项目里是怎么设计的？

### 参考答案
拦截器是 axios 提供的"统一切面"，常用来集中处理那些每个请求都要做的横切逻辑：

**请求拦截器**：
- 给非白名单接口统一附加 `Authorization: Bearer xxx`
- 拿不到 token 时**立刻 reject**，避免无效请求裸发到后端（很多项目这里偷懒直接放行，会偶发 401）
- token 即将过期时调用 refreshToken，并把"过期期间到达的请求"暂存，刷新成功后用新 token 重放
- 加 traceId、设备信息等通用 header

**响应拦截器**：
- 401：清本地登录态、提示"登录失效"、跳登录页；要加并发锁避免多个 401 同时触发重复 toast 和重复路由跳转
- 403：提示无权限
- 5xx：统一兜底提示"服务异常"
- 业务码（比如后端约定 `code !== 200` 视为失败）也可以在这里统一抛出，让调用方只 try/catch 异常路径

我项目里的设计有两个细节：

1. **白名单的前后端一致性**：前端拦截器的白名单和后端 `WebConfig.excludePathPatterns` 一一对应（登录、刷新 token、注册），避免前后端各自维护漂移。
2. **白名单接口的 401 不触发"登录失效"跳转**：登录接口本身的 401 是"账号密码错误"业务错误，应交给登录页处理，不能误触发 logout 跳转。

## 15. 多个请求同时 401 时怎么避免重复弹"登录失效"提示？

### 参考答案
最简单可靠的方法是在响应拦截器里加一个**模块级静态锁**，比如：

```ts
private static unauthorizedHandled = false;

private static handleUnauthorized() {
  if (PureHttp.unauthorizedHandled) return;
  PureHttp.unauthorizedHandled = true;
  useUserStoreHook().logOut();
  message("登录已过期", { type: "warning" });
  setTimeout(() => {
    PureHttp.unauthorizedHandled = false;
  }, 1500);
}
```

要点：
- **加锁前置判断**：第一个 401 进来执行后续 401 直接 return
- **延时释放**：路由跳转 + 重新登录大约耗时 ≈ 秒级，1500ms 足够覆盖一次跳转过程
- 也可以用更精细的方案：只在 token 真正变化或登录页加载完成时再释放锁。但延时方案足够简单且对用户体验已经无感

类似的去重思路也适用于：
- token 刷新接口的并发去重（`isRefreshing` flag + 请求队列重放）
- 防抖按钮提交防重复
- 全局错误 toast 去重

---

## Q: 业务状态需要"时间到了自动切换"（如报名截止 → CLOSED），你会怎么设计？

**答**：我在本项目里用了"**惰性闭环**"方案，而不是定时任务。

**具体做法**：在 `ExhibitionServiceImpl#listByRegistrationStatus` 和 `detail` 这两个企业门户入口，每次查询前调用一次幂等 UPDATE：

```java
update.eq(registrationStatus, "OPEN")
      .isNotNull(registrationDeadline)
      .lt(registrationDeadline, LocalDate.now())
      .set(registrationStatus, "CLOSED");
```

**为什么不用 `@Scheduled`**：
1. 少一个"可能挂掉 / 忘了开 / 时区错配"的故障面；
2. 幂等 UPDATE 无副作用，多次调用零成本；
3. 用户看到的状态**永远**是最新的，不存在"定时任务没跑完就被用户看到旧状态"的时序问题。

**什么时候用定时任务**：
- 状态切换需要触发下游动作（发邮件、写日志、调三方），惰性修改没有钩子；
- 查询 QPS 极高（C 端商品列表 > 10k QPS），每次查询再 UPDATE 代价太大，这时用定时任务 + 查询快照。

本项目是管理系统，QPS 低，惰性闭环是最低运维成本的解。

---

## Q: 前端按钮加了 disabled 就等于接口安全吗？

**答**：不等于。前端 disabled 只是 UX 层的防护，能阻止**正常用户误点**，但无法阻止：

- 用 DevTools / Postman 直接发请求
- 用脚本批量调接口
- 浏览器插件修改 DOM 去掉 disabled

接口安全必须**在后端做独立校验**。

**我在本项目里发现过这个问题**：展会详情页的"立即预约"按钮前端判断 `registrationStatus === OPEN` 来 disable，但后端 `/api/exhibition-booth/reserve` 完全不校验展会状态，用 Postman 直接发请求可以给已截止报名、已归档的展会下单。

**修复**：在 Service 的核心方法 `doReserveOne` 开头加三条校验（展会存在 + 报名状态 OPEN + 未归档未取消）。**关键细节**是把校验放在**共享的最底层方法**里，而不是 controller——因为单个预约和批量预约都共用这个方法，放底层就一处生效、两处受益。

**延伸**："三层防御"：前端 disabled（UX）+ 路由守卫（UX）+ 后端校验（安全）。前两层可被绕过，只有第三层是底线。

---

## Q: 业务字段"国内/国外"该让用户手填还是自动推？

**答**：本项目里我把**自动反推从 venue.country 推出**作为唯一真源。

**背景**：一开始让管理员在新增展会表单里手动选"国内展会/国外展会"。后来发现：
- 场馆选了"深圳国际会展中心"，类型却选成"国外展会"的脏数据进数据库
- 下游"随行人员"按钮的展示完全依赖 `exhibition.type`，于是深圳展会的企业用户也看到了随行人员按钮
- 完全违背业务："随行人员"只为国外展会（需办签证）设计

**反推源头原则**：业务关键字段不能信任表单输入，要从更稳定的数据源反推：

```java
private void alignExhibitionTypeWithVenue(Exhibition e) {
    var venue = venueService.getById(e.getVenueId());
    if (venue == null) return;
    boolean domestic = "中国".equals(venue.getCountry().trim());
    e.setType(domestic ? "国内展会" : "国外展会");
}
// 在 save() 和 update() 里强制调用
```

**坑点**：我发现这个方法**项目里早就存在了，但 save/update 都没调用它**——是一段死代码。Code Review 时我的教训是："方法存在 ≠ 方法被执行"，必须用 IDE 的 Find Usages 或 `grep "alignXxx("` 验证调用路径。

**延伸**：类似场景还有——下单金额不信前端传来，必须后端按商品 × 数量重算；用户权限不信 JWT 里的 role，必须每次查 DB；优惠券可用性不信前端，必须后端按规则重判。

---

## Q: 管理员想给一个"已经有企业预约"的展会换场馆，系统应该怎么处理？

**答**：我在本项目里选了**强硬方案——直接拒绝操作**，而不是尝试"智能迁移"。

**原因**：换场馆意味着旧场馆的 booth 外键全部失效。三个具体危害：
1. 已 RESERVED / SOLD 的 `exhibition_booth.booth_id` 指向旧场馆的 booth，新场馆没这些 booth，企业端展位图会渲染出"幽灵展位"
2. `initExhibitionBooths` 会把 `boothCount` / `availableBoothCount` 覆盖为新场馆的展位数，已预约的计数直接丢失
3. 展位编号可能冲突（新旧场馆都有 A01，企业看到的是哪一个？）

**实现**：

```java
long nonAvailable = exhibitionBoothService.count(
    eq(exhibitionId, id).ne(status, "AVAILABLE"));
if (nonAvailable > 0) {
    throw new BusinessException(
        "该展会已有 " + nonAvailable + " 条企业预约记录，无法更换场馆。请先处理已有预约后再操作。");
}
// 此时才可以安全全删旧展位 + 按新场馆重新初始化
```

**为什么不做"智能迁移"**：
- "迁移"语义不清：旧 A01 对应新场馆的哪个 booth？面积价格不同怎么办？
- 成本高但收益低：换场馆是低频操作，把复杂度留给管理员手动处理反而更可控
- 业务沟通成本低：对企业用户"系统不会自己改"远比"系统不知道为什么改了" 更可信

**延伸**：这也是"禁止比处理更好"的一个例子。涉及旧外键残留的重构，优先让调用方清理前置条件，而不是在代码里兜底所有遗留分支。

---

## Q: 改了代码但浏览器没生效，你一般怎么排查？

**答**：按"从可能性最高到最低"的顺序排查：

1. **浏览器缓存**：硬刷新 `Ctrl+Shift+R`，或 DevTools 的 Network 勾选 Disable Cache。
2. **后端没重启**：Spring Boot 改 Java 代码必须重启进程（不像 JRebel 有热加载），检查端口是否还是旧进程占用（`netstat -ano | findstr :8080`）。
3. **前端 HMR 失效**：Vite 偶发 HMR 脏，改配置文件或删 `node_modules/.vite` 缓存重启 dev server。
4. **改错了文件**：这是本项目我踩过的坑——仓库里有 `src/views/exhibition/index.vue` 和 `src/views/exhibition/current/index.vue` 两份职责重叠的页面，路由实际只注册了 `current/index.vue`，另一个是死代码。我改了死代码半天没效果，全工程 `grep` 一下引用才发现。
5. **打包器没编译**：TypeScript 编译失败但 dev server 还挂着旧产物，看终端输出有没有红字报错。

**教训**：项目里存在 `index.vue` + `xxx/index.vue` 这类相近命名时特别危险。大型项目应该定期用 `unimported` / `knip` 之类的工具清理死代码，避免反工。

---

## Q: 前端 axios 拦截器里，后端返回 HTTP 200 但响应体 `code: 500` 的业务失败，你会怎么处理？

**答**：业界标准做法是**把业务码识别放在响应拦截器里统一处理**，而不是让每个页面各自 `if (res.code !== 200)` 去判。

**为什么不能每页自己判**：
- 重复劳动，几十个页面抄几十遍，漏一个就是静默失败——用户看到"成功" toast 但数据其实没改
- toast 文案风格散落在各页，难统一
- 401 需要全局跳登录，只能在拦截器做

**拦截器层应该识别两层错误**：
1. **传输层**（HTTP 状态码）：`error` 分支，走网络错误 / 401 跳登录 / 5xx 重试
2. **应用层**（响应体 `code` 字段）：`response` 分支里判 `code`，非成功码弹 toast + `Promise.reject`

**我在本项目踩过的坑**——拦截器只认 `code === 200` 算成功，结果**侧边栏菜单全挂了**。排查发现项目里**两种成功码约定并存**：

- `code === 200`：后端 `ApiResult.success` 的主流约定
- `code === 0`：`RouteController` 异步路由接口和 vue-pure-admin 模板自带的角色/菜单/日志等 mock 页面的约定

改成**白名单式放行**两种成功码才解决：

```ts
if (body.code !== 200 && body.code !== 0) {
  if (body.code !== 401) message(body.message, { type: "error" });
  return Promise.reject(body);
}
```

**延伸**：这个问题揭示了一个更重要的原则——**全局拦截器的边界条件必须先摸清再动手**。改动前应该全工程 grep `code ===`、`code:\s*0` 等模式，把所有现有约定列出来。改正确了能一次治愈几十个页面的静默失败；改错了也会同时击穿几十个页面。

---

## Q: 设计一个"取消订单"功能，你会怎么处理定金/违约金？

**答**：取消不能一刀切"全退"，要做**阶梯式违约规则**，这是现实预付交易的通用做法（机票、酒店、培训课程都这么干）。

**本项目的三档设计**：

| 业务阶段 | 取消成本 | 前端 UX |
|---|---|---|
| RESERVED（审核中） | 全退定金 | warning 级别弹窗 |
| SOLD（已审核） | **没收定金** | error 级别弹窗 + ⚠️ + 明示金额 |
| SOLD & 已付清 / 展会将开始 | 禁止取消 | 按钮直接不展示 |

**为什么 SOLD 要没收**：展位已为你锁定，场地方已投入审核与调度成本。0 成本取消会让系统失去约束力，企业随时反悔。

**财务实现关键点**（`payment` 聚合表的边界）：

```
一个企业在一个展会预约多个展位 → 共享一条 payment 记录（聚合）
取消一个 booth 时要同步更新：
  receivable -= boothPrice（该展位不再欠款）
  received   保留 deposit 部分（作为违约金收入）
  remark    += "展位 A01 违约取消，没收定金 ¥1200"
```

**边界坑**：单展位整单取消时 receivable 降为 0，但 received 还有 1200，会出现"应收 0 已收 1200"的歧义数据。对策——把记录整体标为 COMPLETED，receivable = received = deposit 保持等价，作为违约金收入归档。

**表结构决策的取舍**：
- 方案 A：把违约信息写到 `remark` 字符串里（毕设选这个，不改 schema）
- 方案 B：新增 `payment.forfeit_amount` 字段 / `payment_forfeit` 独立表（生产环境规模大了再升级）

**延伸 UX 原则**：代价越大，警告越重。这不是装饰，是**对抗用户习惯性点 OK** 的工程手段：
- 小额退款 → warning 黄色弹窗
- 违约没收 → error 红色弹窗 + 明示金额
- 不可逆大额操作 → 二次输入确认（让用户手打金额）
- 审计级操作 → 上级审批流程

---

## Q: 给一个未登录就能访问的页面（如展会浏览），鉴权要在哪几层放白名单？为什么？

**答**：要在**三层**同时打洞，少一层都会跳登录或 401：

| 层 | 不放行的后果 |
|---|---|
| **后端 JWT 拦截器**（`WebConfig#excludePathPatterns`）| 接口直接返回 401 |
| **前端 axios 请求拦截器**（`PureHttp` 的 `whiteList`）| 请求能发出去，但后端 401 后前端拦截器会把它当成"登录过期"再次跳登录 |
| **前端路由守卫**（`router.beforeEach`）| 访问页面 URL 时直接拦回 `/login`，请求都发不出去 |

**这三层独立工作互不知情**——后端只关心 token，前端只关心当前用户态、路由只关心路径，每层都有自己一套放行逻辑。

**本项目设计要点**：
1. **前缀对齐**：三层用同一个业务概念
   - 后端 `/api/public/**`、前端 axios `/api/public/`、路由 `/expo`
2. **抽 helper 函数**：路径判断写成 `isInPublicPortal(path)`，不要散落 `path === '/expo' || path.startsWith('/expo/')` 这种判断
3. **注释互相提及**：每层的代码注释里**显式标注**"和另外两层联动"，新人改一处会记得改另外两处

**对比方案**：用 API Gateway（Spring Cloud Gateway / Nginx）做统一鉴权层，后端服务本身不暴露公网。这是企业级标准方案，但毕设规模用不上。

---

## Q: 你写了 `IFNULL(highlights, '默认')` 给字段填默认值，跑完发现没生效，可能的原因是什么？

**答**：很可能 **`highlights` 字段是空字符串 `''` 而不是 `NULL`**。

`IFNULL(a, b)` 的语义是 **"a 是 NULL 才返回 b，否则返回 a"**——空字符串不算 NULL，所以 IFNULL 把 `''` 当成"已有值"原样返回。

**为什么字段会是 `''` 而不是 NULL**：典型场景是迁移脚本里加字段时写了 `NOT NULL DEFAULT ''`：
```sql
ALTER TABLE exhibition ADD COLUMN highlights TEXT NOT NULL DEFAULT '';
```
这样新字段对所有已有行都默认填 `''`，永远不会触发 IFNULL。

**正确写法**：判空逻辑必须显式覆盖两种"空"：
```sql
UPDATE exhibition
SET highlights = '默认值'
WHERE highlights IS NULL OR highlights = '';
```

或者用更紧凑的 `COALESCE(NULLIF(...))` 组合：
```sql
SET highlights = COALESCE(NULLIF(highlights, ''), '默认值')
-- NULLIF 把 '' 转成 NULL，COALESCE 拿到 NULL 才用默认值
```

**延伸：SQL 中"空"的三种表达**：
| 状态 | `IFNULL` 触发 | `IS NULL` | `= ''` |
|---|---|---|---|
| `NULL` | ✅ | ✅ | ❌ |
| `''` 空字符串 | ❌ | ❌ | ✅ |
| `'   '` 空白字符串 | ❌ | ❌ | ❌（要 `TRIM(col) = ''`） |

**推论：`NOT NULL DEFAULT ''` 是个反模式**。它绕过了 NULL 检查（业务代码不用判空了），但也让所有判空 SQL 都变成"两件套"甚至"三件套"。新加字段时要么允许 NULL、要么 DEFAULT 一个有意义的值，避免用 `''`。

---

## Q: 数据库设计有缺陷（多个展会共用同一条 venue 记录，导致 city 字段无法准确表达每个展会的城市），但你不能动 schema，怎么让前端正确显示城市？

**答**：选**改代码（加解析层）**，而不是**修数据（写 SQL UPDATE）**。

**为什么修数据走不通**：venue#4 同时关联泰国/越南/日本三场展会，但 venue.city 只有一个值。多条 UPDATE 顺序执行最后一条赢，永远不可能让 venue#4 同时显示"曼谷+胡志明+东京"——这是数据建模问题，不是数据脏。

**改代码方案**：在后端 VO 装配时按展会名关键词解析城市，绕开 venue.city：
```java
private static final String[][] CITY_KEYWORDS = {
    {"汉诺威", "汉诺威"}, {"CES", "拉斯维加斯"}, {"莫斯科", "莫斯科"},
    {"东京", "东京"}, {"巴黎", "巴黎"}, {"曼谷", "曼谷"}, {"泰国", "曼谷"},
    {"北京", "北京"}, {"上海", "上海"}, {"广州", "广州"}, ...
};

private String resolveCity(Exhibition e, Venue venue) {
    // 1. 优先按展会名匹配关键词（"日本东京机械" → "东京"）
    for (String[] kv : CITY_KEYWORDS) {
        if (e.getName().contains(kv[0])) return kv[1];
    }
    // 2. 退化：从 location 字段抽 "XX市" 前缀
    if (e.getLocation() != null) {
        int idx = e.getLocation().indexOf("市");
        if (idx > 0 && idx <= 3) return e.getLocation().substring(0, idx);
    }
    // 3. 兜底：用 venue.city
    return venue == null ? null : venue.getCity();
}
```

把所有 `venue.getCity()` 调用替换成 `resolveCity(exhibition, venue)`——一次改动、全局生效，原始 venue 表保持不动。

**决策依据：什么时候选改数据 vs 改代码？**
| 选改数据 | 选改代码（fallback 解析） |
|---|---|
| 脏数据是有限的历史问题 | 脏数据会持续产生 |
| 多个消费方都读同一张表 | 数据消费方单一可控 |
| schema 设计本身没问题 | schema 设计本身有缺陷 |
| 改 schema 成本可接受 | schema 不能动 / 影响范围太大 |

**fallback 链设计原则**：N 层兜底，**绝对不返回 null**，否则前端要 N 处加 `?? ''`，传染性强。本项目这个解析器的三层 fallback：关键词 → location 抽前缀 → venue.city → 哪怕全失败也用空串兜底。

**类似套路**适用于：地址里抽省/市/区、手机号抽运营商、email 抽域名分类，所有"非结构化字段抽结构信息"场景。

---

## Q：为什么管理员注册要走"超管审核"而不是公开注册？

### 标准答案
基于**最小特权原则（Principle of Least Privilege）**。管理员账号在本系统拥有 `*:*:*` 全权限，可以查看所有企业、修改所有展会、删除所有数据。如果允许公网自助注册即时获得这种权限，等于把整个平台敞开放在攻击面上。所以采用**注册即 PENDING，超管审核通过才能登录**的工作流，把"权限授予"这个动作收敛到运营人员手里。

### 具体怎么实现的（讲清楚状态机）

```
[公网访客]
   │
   ▼
注册 → INSERT sys_user (status='PENDING', is_super=0, role='ADMIN')
   │
   ▼
登录 → login() 校验 status：
   - PENDING  → 抛 "申请审核中"
   - ACTIVE   → 发 Token，正常登录
   - REJECTED → 抛 "已被拒绝：{rejectReason}"
   - DISABLED → 抛 "账号已禁用"
   │
   ▼
[超管在后台]
   │
   ├─ 通过：UPDATE status='ACTIVE', approved_by, approved_time
   └─ 拒绝：UPDATE status='REJECTED', reject_reason, approved_by, approved_time
```

### 为什么权限校验放 Service 层而不是拦截器/注解？
项目里既没接 Spring Security 也没接 Sa-Token，自己写一个 `@RequireSuper` 注解 + AOP 也行，但成本高。直接在 Service 方法开头调 `ensureSuper(operator)` 工具方法，**强制每个审核接口在业务代码里出现一次校验调用**，IDE 能直接看到，不依赖配置正确性——「显式优于隐式」。

### 为什么要 `is_super` 字段？
不加这个字段的话，所有 `role='ADMIN'` 的账号都能审核。这会出问题：
- 普通管理员 A 审核了申请人 B
- B 通过后变成管理员，又能审核申请人 C
- C 通过后能审核 D
- ... 形成"管理员繁殖链"，第一道闸门（超管审核）形同虚设

所以必须有"超管"这个不可被自助晋升的特殊层级。`is_super=1` 只能由 SQL 直接 UPDATE，公网注册接口写死 `is_super=0`。

### 兼容老数据的坑
新加 `status` 校验后，**已有的用户如果 status=NULL 会被怎么处理？**
代码里写的是 `if (status != null) { switch... }`，NULL 直接走通过分支。这是有意为之：
- 升级前的所有用户都是 NULL（之前没人写这个字段）
- 必须迁移 SQL 先 `UPDATE sys_user SET status='ACTIVE' WHERE status IS NULL`，再上线代码
- 即使 SQL 没跑，代码也能 fallback 让老用户登录，避免线上故障

这是「灰度兼容」思路：**新校验在面对未知历史数据时，应当宽容；面对新数据，应当严格**。

### 文案为什么要分情况？
- 密码错误 → "用户名或密码错误"（模糊化，防用户名枚举攻击）
- 状态拦截 → "申请审核中" / "已被拒绝：{原因}"（明确，引导用户下一步）

区别在于：密码错误时用户**不应**知道账号是否存在，否则攻击者可以爆破用户名；但 status 拦截时账号肯定存在（密码也对了），明确告知不会泄露额外信息，反而避免用户重复尝试。

### 关键陷阱可以聊
1. **审核幂等性**：每个 approve/reject 都要校验当前 status='PENDING'，否则审计字段会被反复点击的人覆盖
2. **不能审自己**：防御性代码，虽然超管 status 不会是 PENDING，但留个保险
3. **拒绝原因必填**：DTO 用 `@NotBlank + @Size(2,200)` 强校验，避免审核员"无理由拒绝"
4. **前端浅层 + 后端深层双闸门**：菜单 `roles=['admin']` 让普通管理员也能看到审核页，但操作时由后端 `ensureSuper` 真正把关。前端永远不能作为安全屏障，这是底线

## 30. Spring Boot 3 中密码长度校验为什么用 `@Size` 而不是 `@Length`？

### 参考答案

Spring Boot 3 使用的是 Jakarta Validation 体系，标准校验注解在 `jakarta.validation.constraints` 包下。字符串长度校验应优先使用标准注解：

```java
@Size(min = 8, max = 18, message = "密码长度在 8 到 18 个字符")
```

`@Length` 通常是 Hibernate Validator 的扩展注解，不属于 Jakarta 标准注解。如果错误导入成 `jakarta.validation.constraints.Length`，项目会在编译期直接报“找不到符号：类 Length”。

所以我的处理原则是：DTO 参数校验优先用标准注解，例如 `@NotBlank`、`@Size`、`@Pattern`；只有标准注解表达不了的场景，才考虑引入 Hibernate Validator 扩展注解，并且要确认 import 包路径正确。
