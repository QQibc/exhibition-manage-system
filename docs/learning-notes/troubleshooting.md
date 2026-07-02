# 数据分析模块问题日志

## 1. 数据分析接口返回旧的 Mock 风格固定值

### 现象
数据分析页面已经请求真实后端接口，但接口返回的仍然是固定统计值，例如 `3,260㎡`、`¥1,268,000`，和数据库当前业务数据不一致。

### 原因
后端分析服务代码虽然已经修改为真实聚合逻辑，但本地运行的仍是旧的 Spring Boot 进程，`8080` 端口被旧进程占用，导致新进程无法成功启动。

### 对策
先通过 `netstat -ano | findstr :8080` 查出占用端口的 PID，再使用 `taskkill /PID <PID> /F` 结束旧进程，随后重新执行 `mvn spring-boot:run` 启动新版本服务。

## 2. 数据分析结果严重失真

### 现象
分析页出现了 `0`、`1`、`2`、`8`、`9` 这类异常展会名称，总目标面积和总收款金额明显偏大，面积完成率直接显示为 `100%`。

### 原因
数据库中混入了多条测试残留数据：
- `exhibition` 表存在纯数字展会名和异常目标面积。
- `payment` 表存在超大金额、异常完成率、纯数字企业名和展会名。
- `participation` 表存在超大展位面积和纯数字关联名称。
这些脏数据被分析聚合逻辑直接纳入统计，导致结果偏离真实业务。

### 对策
一方面清理历史脏数据；另一方面在 `AnalysisServiceImpl` 中增加防御性过滤逻辑，对纯数字展会名、纯数字企业名、异常金额、异常完成率、异常展位面积进行过滤，避免测试数据再次污染统计结果。

## 3. 命令行直连 MySQL 排查失败

### 现象
使用命令行查询数据库时出现 `Access denied for user 'springboot_user'@'localhost'`。

### 原因
项目 JDBC 实际配置使用的是 IPv6 地址 `::1`，并且密码为 `springboot123`。命令行最初使用了错误密码和 `127.0.0.1/localhost`，导致授权不匹配。

### 对策
排查数据库问题时应先读取 `application.yml`，确保主机、端口、用户名和密码与 Spring Boot 项目保持一致，再执行 SQL 查询。

## 4. 真实联调后数据库样例数据不适合展示

### 现象
虽然接口已经切换到真实数据库，但页面中的企业、展会、参展、收款和随行人员数据量偏少，且业务链路不够完整，不利于毕设演示和功能验收。

### 原因
初始化 SQL 只提供了极少量基础样例数据，后续联调过程中又清理过一批测试脏数据，导致数据库虽然“可用”，但不够“好看”和“像真实业务场景”。

### 对策
单独新增 `src/main/resources/sql/demo-data.sql`，通过先清空核心业务表、再按统一业务链路插入企业、联系人、展会、收款、参展、随行人员演示数据的方式，构造一套结构完整、统计结果合理、适合页面展示和答辩演示的数据库样例。

## 5. 通知 Controller 写死 userId=1，企业用户拿不到自己的通知

### 现象
管理员审核预约通过/拒绝后，企业用户铃铛永远显示 0 条新通知，但管理员自己反而能看到本属于企业的"预约通过"通知。

### 原因
`NotificationController` 里 `getList` 与 `markAllAsRead` 直接传 `1L`：
```java
notificationService.getListGroupByCategory(1L);
```
而审核通过时 `createBizNotification(..., eb.getEnterpriseId())` 把通知写给的是企业用户的真实 id。所有非 1 号用户的通知都无法读取。

### 对策
Controller 从 `ServletUtils.getCurrentUsername()` 取出 JWT 拦截器写入的用户名，再 `userMapper.selectByUsername` 拿到当前用户 id，按当前用户隔离查询。同时新增 `/api/system/notification/unread-count` 让前端铃铛红点直接读分类计数，避免拉全量后再过滤。

## 6. 多展位企业付尾款时整单被误判为已付清

### 现象
企业 A 在同一展会预约展位 B1、B2，定金累加在同一条 Payment 里。点击 B1 的"支付尾款" → 系统把整条 Payment 直接标记 `COMPLETED`、已收 = 应收。结果 B2 实际还未付款，前端却显示"已付清"。

### 原因
`payBalance` 旧实现用 `payment.setReceivedAmount(payment.getReceivableAmount())` 一次性补满整条聚合记录；同时 `convertToVOList` 又把整条 Payment 的状态塞给每个展位的 VO，导致所有展位共享同一个状态值。

### 对策
- `ExhibitionBooth` 表新增 `payment_status` 字段，按"展位维度"独立记录定金已收 / 尾款待收 / 已付清。
- `payBalance` 改为只补当前展位价格 × 60% 到 `received`，整单 `received >= receivable` 时才推进为 `COMPLETED`。
- `convertToVOList` 直接读 `eb.paymentStatus`，不再聚合。
- 写迁移脚本 `migration-add-booth-payment-status.sql` 兼容历史数据。

## 7. 国际展会随行人员补全提醒永远不触发

### 现象
定时任务 `scanInternationalPersonnel` 每天扫描，但从未给国外展会的企业生成"录入随行人员"待办。

### 原因
代码里写的是 `.eq(Exhibition::getType, "国际展会")`，而数据库 `exhibition.type` 实际值是 `"国外展会"`。字符串永远匹配不上。

### 对策
对齐为 `"国外展会"`。同步把前端 `my-reservations` 中 `row.exhibitionType === 'OVERSEAS'` 改为 `=== '国外展会'`。

## 8. 多展位参展记录的展位面积被覆盖，未按展位累加

### 现象
同一企业在同一展会确认（SOLD）多个展位后，“参展管理/参展记录”里 `boothArea` 只显示某一个展位面积，导致统计与展示不准确。

### 原因
审核通过时自动创建参展记录的逻辑只读取当前展位面积并写入 `participation.booth_area`，且存在参展记录时直接 return，导致后续确认的展位不会参与面积合计。

### 对策
把参展记录创建逻辑改为“创建或更新”：每次审核通过都重新统计 `exhibition_booth` 中该企业该展会所有 `SOLD` 展位的面积并求和写回，同时把聚合 Payment 的 `receivedAmount/paymentStatus` 同步进 participation。

## 9. 取消预约后展位需要重新可预约，同时还要保留取消记录

### 现象
企业取消预约后，如果直接把 `exhibition_booth` 记录重置为 AVAILABLE 并清空字段，会丢失取消前的企业信息、预约时间等审计数据；但如果仅标记取消又不释放展位，则地图上无法再次预约。

### 原因
当前系统把 `exhibition_booth` 同时承担了“当前展位状态”和“预约记录”的角色：只有一条记录时，既要展示当前可预约，又要保留历史。

### 对策
采用折中方案：取消预约时将状态标记为 `CANCELLED` 并保留企业信息；展位地图展示与可用展位统计将 `CANCELLED` 视为 `AVAILABLE`，从而“释放展位”且保留取消记录。若后续需要保留多次取消/拒绝的完整历史，需要引入单独的预约历史表。

## 10. 定时任务/重复操作导致通知堆积

### 现象
通知中心的 TODO/MESSAGE 可能在短时间内出现大量重复项（相同业务类型与业务ID）。

### 原因
`createBizNotification` 每次调用都会直接插入一条通知记录，没有任何去重策略。

### 对策
在 `NotificationServiceImpl.createBizNotification` 中做 24h 去重：同一用户 `userId+category+bizType+bizId` 在 24 小时内已存在且未 PROCESSED，则不再新增。

## 11. 新增展会的轮播图/封面图只能手填 URL，交互不符合预期

### 现象
管理员新增/编辑展会时，“轮播图URL/封面图URL”是一个输入框，必须手动粘贴图片地址，用户体验较差。

### 原因
前端表单直接用 `el-input` 绑定 `exhibitionForm.bannerImage`，没有复用系统已有的图片上传接口。

### 对策
把表单字段改为 `el-upload`：上传成功后将后端返回的图片 URL 自动回填到 `bannerImage`。后端已有通用上传接口 `/api/upload/image` 可复用。

## 12. 企业端“我的预约”点击随行人员跳转 404

### 现象
企业账号在“我的预约”中点击“随行人员”按钮，页面跳转到 404。

### 原因
按钮跳转路径为 `/portal/companion-manage`，但企业门户路由模块 `portal.ts` 中未配置该路由。

### 对策
在企业门户路由中新增隐藏路由 `/portal/companion-manage`，复用随行人员管理页面组件；同时随行人员页面读取 query 中的 `enterpriseName/exhibitionName` 自动带入筛选条件。

## 13. 展会中心默认封面/轮播图不显示（看不到图片）

### 现象
展会中心页面轮播图与卡片封面区域显示为空白/仅有文字，展会未上传封面时也未能显示默认封面。

### 原因
前端使用 `background-image: url(${dataUri})` 设置 SVG dataURI 时，若 dataURI 中包含特殊字符（如引号、换行、编码后的 `%` 等），部分浏览器/样式解析场景对不带引号的 `url(...)` 兼容性较差，导致背景图被解析失败。

### 对策
将写法调整为 `backgroundImage: url("${uri}")`（为 URL 增加引号），使普通图片 URL 与 SVG dataURI 均能稳定渲染。

## 14. 多楼层场馆“第2层”展位选择为空白

### 现象
展位选择页面第1层正常显示网格与展位数据，但切换到第2层后显示空白/无展位。

### 原因
历史展位生成脚本中，插入 booth 时 `floor` 字段被固定写死为 `1`，导致数据库中只存在 1 楼展位。
同时 booth 表唯一键为 `(venue_id, booth_no)`，不支持同一场馆不同楼层存在相同 `booth_no`（如 1楼 A01 与 2楼 A01）。

### 对策
1) 将 booth 表唯一键调整为 `(venue_id, floor, booth_no)`。
2) 编写迁移脚本：对 `venue.floor_count > 1` 且缺失楼层展位的场馆，复制 1 楼展位到其它楼层（仅 floor 变化）。

## 15. 默认封面图反复"不显示"——最终采用项目本地静态资源

### 现象
即便修复了 `background-image` 的 dataURI 引号兼容问题、并尝试改用线上图床（如 Unsplash）后，部分网络环境下默认封面仍偶发空白；下载到 `public/assets/exhibition-banners/` 的图片打开后是 1-2KB 的 HTML 错误页（被防火墙/重定向劫持）。

### 原因
- dataURI/CSS 解析在不同浏览器/Vue template 编译场景存在边界差异。
- 线上图床受 IP/区域/防火墙限制，下载链接可能被替换为 HTML 错误页，文件名仍是 `.jpg/.png` 但内容并非真实图片。

### 对策
1) 不再依赖外网图床，统一改为项目内置静态资源 `public/assets/exhibition-banners/{zhijia.jpg, low-altitude.jpg, humanoid.jpg, e-drive.png, auto-eee.png}`。
2) 渲染从 `background-image: url(...)` 改为 `<img :src="..." />`，避免 CSS `url()` 对各种 URL 形态的解析差异。
3) 校验放置的图片文件大小与内容（避免误把 HTML 错误页当成图片）。
4) `public/` 目录在 Vite 中被原样发布到根路径，无需 import，直接以 `/assets/...` 作为 src 即可，部署到 Nginx 也无需特殊配置。

## 16. 随行人员管理的交互优化：跳转新页面 → 侧边抽屉

### 现象
"我的预约"中点击"随行人员"会通过路由跳转到独立的随行人员管理页（`/portal/companion-manage`），用户每次需要切页 + 用 query 筛选，操作链路长且容易丢失上下文。

### 原因
最初为了复用已有的随行人员管理页面，直接用了路由跳转 + query 传参的方式。该页是后台管理向的全功能页（含查询、批量、导入导出），用在企业自助场景里偏重。

### 对策
新增一个轻量抽屉组件 `views/portal/my-reservations/components/CompanionDrawer.vue`：
- 上下文（企业 + 展会）由父组件锁定传入，抽屉内不可改动，避免误改归属。
- 抽屉内提供"列表 ↔ 表单"两态切换：常用的新增/编辑/删除全部在抽屉内闭环。
- 复用现有 `@/api/companion` 接口，不动后端、不动原管理页。
- 原 `/portal/companion-manage` 路由保留，仅作为后台/管理员入口，不再是企业操作主路径。

## 17. "改了代码不生效"——同名重复页面引发的迷惑现象

### 现象
对"新增展会"表单做了字段顺序与自动联动改造，但浏览器实际打开仍是旧版（字段顺序、占位符均未变化），仅有部分逻辑（如选择场馆后回填地点）生效。

### 原因
工程里存在**两份职责高度重叠的页面**：
- `src/views/exhibition/index.vue`（995 行）
- `src/views/exhibition/current/index.vue`（1072 行，功能超集）

而路由 `router/modules/exhibition.ts` 实际只注册了 `current/index.vue`。`exhibition/index.vue` 是历史遗留下来的孤儿文件，没有任何 `import` 或路由引用，但仍存在于仓库中，容易让人误以为它是"主文件"，对它做的修改自然不会生效。

### 对策
1. 用 `grep "views/exhibition/index"` 全工程检索引用；零结果即可判定为死代码。
2. 直接删除孤儿文件，仓库里只保留 `current/index.vue` 一份真源。
3. 后续维护展会管理只改一个文件，不再有"两份不同步"的风险。

### 教训
- 改 UI 没生效时，第一时间排查"是否改对了文件"——尤其是当项目里存在 `index.vue` + `xxx/index.vue` 这类相近命名时。
- 大型项目应定期做死代码清理（无 import / 无路由 / 无字符串引用），可以用工具化方式（如 `unimported`、`knip`）批量定位孤儿模块。

## 18. token 丢失时 axios 仍裸发请求导致的偶发 401

### 现象
展会中心页面偶发 `GET /api/exhibition-type/list 401 (Unauthorized)`，控制台只有这一个错误，其它接口看似正常。重新登录后页面恢复，但同一台机器换了页面或重启项目后又会复现。

### 原因
`@/utils/http/index.ts` 的请求拦截器在 `getToken()` 拿不到 token 时走了一个"静默兜底"分支：直接 `resolve(config)` 把请求放出去——结果是请求带着空 `Authorization` 头到了后端，被 `JwtInterceptor` 直接判 401。

同时响应拦截器对 401 没有任何全局处理，仅 `Promise.reject($error)` 抛给业务层，导致：

1. 业务代码（如 `loadTypes`）只是 `console.error` 然后吞掉，用户看不到"登录失效"的明确反馈
2. 不同页面对 401 的处理各不一致，重复造轮子

token 丢失的常见触发：

- 多 tab 中一个 tab 退出登录，另一个 tab 仍残留旧路由状态
- localStorage / Cookie 被外部清空
- 刷新逻辑 `handRefreshToken` 失败但只在 catch 里清状态，没有立刻让正在进行的请求失败

### 对策（前端 `axios` 拦截器加固）
- **请求拦截器**：拿不到 token 且 URL 不在白名单（`/login`、`/refresh-token`、`/api/register`、`/api/register/**`）时**直接 reject 并触发 `handleUnauthorized`**，不再裸发到后端；与后端 `WebConfig.excludePathPatterns` 严格对齐，避免双方白名单漂移。
- **响应拦截器**：全局拦 401，集中调用 `handleUnauthorized`：
  - `useUserStoreHook().logOut()` 清登录态 + 跳 `/login`
  - `message("登录已过期", warning)` 提示用户
  - 用一个 `unauthorizedHandled` 静态锁防止并发请求同时 401 时**重复跳转 + 重复 toast**，1.5 秒后自动释放
- **白名单接口的 401 不触发跳转**：登录、刷新 token、注册接口的 401 是"账号密码错误"等业务错误，应交由调用方/页面提示，不能误判为"登录失效"。

### 教训
- 鉴权类拦截器永远不要"静默兜底"。token 缺失就要立刻失败，不要让无效请求走一趟后端。
- 全局错误码（401/403/5xx）应在响应拦截器集中处理，业务代码只关心"业务结果"。
- 前后端的白名单要保持一一对应，否则前端放行的接口在后端被拒、或反之，会出现非常隐蔽的 bug。

## 19. 企业门户展会中心显示了已结束的展会

### 现象
企业用户登录后，"展会中心"列表里混着已结束（2025 年的）展会，和 2026 年正在招展的展会一起展示，严重影响观感与决策。

### 原因
`ExhibitionServiceImpl#listByRegistrationStatus` 只按前端传入的 `registrationStatus` 过滤（默认 `OPEN`），没有排除 `status = FINISHED` 的展会。数据库里存在 4 条 `registration_status = OPEN` 但 `status = FINISHED` 的脏组合（历史数据切换状态时漏改），因此会被错误展示。

### 对策
- 在 `listByRegistrationStatus` 查询里追加 `ne(Exhibition::getStatus, FINISHED)` 硬性过滤，企业门户永远看不到已结束展会。
- 查询排序改为 `orderByAsc(startTime).orderByDesc(createdTime)`，"即将开展"的自然靠前，符合企业决策直觉。

### 教训
- 面向 C 端（企业用户）的查询和面向 B 端（管理员）的查询要走**不同的过滤策略**，不能用同一个底层 SQL。
- 数据库里的状态字段多于一个时（这里是 `status` + `registration_status`），要显式考虑它们之间的**组合态**，不能只按其中一个字段取值过滤。

## 20. 报名截止时间已过但 `registration_status` 仍是 OPEN

### 现象
某个展会的 `registration_deadline = 2025-11-30`，当前日期已是 2026-05，但企业门户卡片上仍显示"报名中"，用户点进去还能预约——这是严重的业务异常。

### 原因
- `registration_status` 字段靠管理员手动或状态流转改动，没有任何"基于时间自动变化"的机制。
- 之前的设想是加 `@Scheduled` 定时任务，但担心定时任务挂掉或者忘了开，状态永远不自动纠正。

### 对策（惰性闭环）
在 `listByRegistrationStatus` 和 `detail` 这两个企业门户入口调用一次私有方法 `autoCloseExpiredRegistrations()`：

```java
update.eq(registrationStatus, "OPEN")
      .isNotNull(registrationDeadline)
      .lt(registrationDeadline, today)
      .set(registrationStatus, "CLOSED");
```

一次 UPDATE 把所有超期未关的展会状态改掉。幂等、无副作用、不依赖定时任务就能让状态正确。

### 教训
- 业务闭环不一定要靠定时任务。对于"状态变更条件可由 SQL 表达"的场景，**在查询入口惰性修正**往往更可靠，少一个运维组件（@Scheduled / 外部调度）就少一类挂掉的风险。
- 权衡：惰性修正会让每次列表/详情查询多一次 UPDATE。对 QPS 不高的管理系统完全可接受；高并发场景需要改成定时任务 + 查询时快照。

## 21. "随行人员"按钮错误出现在深圳（国内）展会

### 现象
企业在"我的预约"里，深圳展会这一行居然也有"随行人员"按钮。业务上随行人员仅适用于**国外展会**（需要办签证等）。

### 原因 1：数据与实际场馆不一致
数据库里 id=36 "2026深圳智驾展会"：`type = '国外展会'`，但 `venue_id = 3`（深圳国际会展中心，country = '中国'）。管理员在创建展会时手动选了"国外展会"，后端没做校验就入库了。

### 原因 2：后端有对齐方法但从未被调用（死代码）
`ExhibitionServiceImpl` 里本就存在私有方法 `alignExhibitionTypeWithVenue(exhibition)`：根据 `venue.country` 强制把 `type` 改成 `国内展会` / `国外展会`。但 `save()` 和 `update()` 都没有调用它——这是一段"写了但没接进管道"的死代码。

### 对策
- **代码层（防未来脏数据）**：在 `save()` / `update()` 里显式调用 `alignExhibitionTypeWithVenue(exhibition)`，强制用场馆国家反推展会类型，表单填错也被覆盖。
- **数据层（修历史）**：一条 `UPDATE ... JOIN venue` 语句把所有不一致的行全部修正。

```sql
UPDATE exhibition e JOIN venue v ON e.venue_id = v.id
SET e.type = CASE WHEN TRIM(v.country) = '中国' THEN '国内展会' ELSE '国外展会' END
WHERE v.country IS NOT NULL
  AND ((TRIM(v.country) = '中国' AND e.type != '国内展会')
    OR (TRIM(v.country) != '中国' AND e.type != '国外展会'));
```

### 教训
- **"方法存在" ≠ "方法被执行"**。Code Review 或改 Bug 时要验证关键方法的**调用路径**，搜索一下 `alignXXX(` 的引用才靠谱。IDE 的"Find Usages"就是干这个的。
- 业务关键字段（如"国内/国外"这种影响下游多条分支的分类字段）不能让表单任意填，要基于更稳定的源头（场馆国家、地理编码）自动反推。

## 22. 预约接口绕过前端可以给已截止/已结束的展会下单

### 现象
代码审查时发现：展会详情页的"立即预约"按钮前端有 `:disabled="exhibition.registrationStatus !== 'OPEN'"`，但后端 `/api/exhibition-booth/reserve` **完全不校验展会状态**。只要绕过前端用 Postman / DevTools 直接发请求，就能给已截止报名、已归档、乃至不存在的展会批量预约展位。

### 原因
前端按钮禁用只是**视觉防御**，任何人都能跳过。后端 `doReserveOne` 只校验展位本身是否 AVAILABLE，没有回头确认上游的展会是否允许报名。

### 对策
在 `doReserveOne` 开头加三条业务校验：

```java
Exhibition e = exhibitionMapper.selectById(exhibitionId);
if (e == null) throw ...;
if (!"OPEN".equals(e.getRegistrationStatus())) throw ...;
if ("FINISHED".equals(e.getStatus()) || "CANCELLED".equals(e.getStatus())) throw ...;
```

### 教训
- **"前端按钮灰了" ≠ "接口安全"**。任何前端禁用都只是 UX，后端必须独立重校业务规则。
- 批量接口的校验要放在"核心单元方法"里，而不是只放在 controller，以免漏掉别的入口（这里 `reserveBooth` 单次调用也共用 `doReserveOne`，校验自然覆盖）。

## 23. 换场馆时不校验已有预约导致"幽灵展位"

### 现象
管理员在后台把一个展会的场馆从 A 换成 B，企业端的展位图出现混乱：部分展位无法定位，`availableBoothCount` 和实际列表对不上。

### 原因
`ExhibitionServiceImpl#update` 中换场馆的逻辑：

```java
// 先清除旧的展位数据（仅清除未被预约的）
exhibitionBoothService.remove(eq(exhibitionId, id).eq(status, "AVAILABLE"));
exhibitionBoothService.initExhibitionBooths(id, newVenueId);
```

三个问题叠加：
1. 注释说"已预约的保留提示冲突"，实际根本没有提示或冲突处理，只是默默跳过。
2. 已 RESERVED / SOLD 的 `exhibition_booth` 记录 `booth_id` 指向**旧场馆**的 booth（新场馆没有这些 booth），企业端查询展位图会渲染出"幽灵展位"。
3. `initExhibitionBooths` 最后把 `boothCount`/`availableBoothCount` 直接覆盖为 `booths.size()`，漏算了残留的 RESERVED 记录。

### 对策（强硬方案）
换场馆前先 count 非 AVAILABLE 的记录，若存在直接抛 `BusinessException`，要求管理员先处理（拒绝/取消）已有预约：

```java
long nonAvailable = exhibitionBoothService.count(
    eq(exhibitionId, id).ne(status, "AVAILABLE"));
if (nonAvailable > 0) throw new BusinessException("已有预约，无法换场馆");
// 安全全删再初始化
exhibitionBoothService.remove(eq(exhibitionId, id));
exhibitionBoothService.initExhibitionBooths(id, newVenueId);
```

### 教训
- **注释不能代替实现**。"已预约的保留提示冲突"这种注释写了但没落代码，比没写注释更危险——让 reviewer 以为逻辑到位。
- 涉及"旧外键数据残留"的重构场景，最简单的方案是**禁止操作**，让上游把前置条件清理干净再继续，而不是尝试在代码里处理所有遗留分支。

## 24. 换场馆时弹出"编辑展会成功"toast 但数据库没改成功

### 现象
- 管理员编辑一个已被企业预约的展会，把关联场馆改成另一个场馆 → 点保存
- 页面弹"编辑展会成功"绿色 toast + 弹窗自动关闭，**看起来操作成功**
- 刷新列表发现场馆字段还是旧值，`exhibition_booth` 表也没重建

### 原因（排查链）
刚做完换场馆守卫：后端已加 `BusinessException("该展会已有 N 条企业预约记录，无法更换场馆")` + `@Transactional(rollbackFor = Exception.class)` 回滚。因此：
1. 后端侧事务确实回滚了，数据没变 ✓
2. `GlobalExceptionHandler` 把 `BusinessException` 包装成 `ApiResult.fail(msg)` → HTTP 状态 **200**，响应体 `{code: 500, message: "...", data: null}`
3. **前端 axios 响应拦截器只认 HTTP 状态码**：看到 HTTP 200 直接 `return response.data`，不识别 `code: 500`
4. 页面 `await updateExhibition(payload)` 正常 resolve → 执行 `ElMessage.success("编辑展会成功")` + 关弹窗

根本矛盾：**HTTP 成功 ≠ 业务成功**。后端用 200 + `code: 500` 的约定是常见做法，但前端拦截器没对齐这个约定。

### 对策
改造 `src/utils/http/index.ts` 响应拦截器，识别业务错误码：

```ts
const body = response.data;
if (body && typeof body === "object"
    && typeof body.code === "number"
    && body.code !== 200 && body.code !== 0) {
  // 401 交给错误分支统一处理；其他业务码弹 toast + reject
  if (body.code !== 401) {
    message(body.message || "请求失败", { type: "error" });
  }
  return Promise.reject(body);
}
return response.data;
```

**双成功码坑**：第一版只认 `code === 200`，结果侧边栏挂了——因为 `RouteController` 的异步路由接口以及 vue-pure-admin 模板自带的角色/菜单/日志等 mock 页面用的是 `code === 0` 约定。项目里两种约定并存，必须都放行。

### 教训
- **全局拦截器的边界条件必须先摸清**：改动前全工程 grep 一下 `code ===`、`code:\s*0` 等模式，把所有现有约定列出来再动手
- **"静默失败" 是最难排查的 bug**：它让用户以为操作成功，到数据核对时才暴露，且暴露的地方往往跟根因相隔甚远
- 一个正确的全局拦截器能**同时治愈数十个页面**原本被静默吞掉的业务错误；但反过来改坏了也会**同时击穿数十个页面**，变动要有全量回归意识

## 25. 取消预约"一秒取消、定金秒退"，不符合现实交易场景

### 现象
- 企业预约展位 → 管理员审核通过 → 企业点"取消预约"按钮 → 直接取消成功，定金原路退回
- 从业务角度看完全没约束力：场地方已经为你锁定了展位，你随时反悔零成本走人，系统靠什么留住交易？

### 原因
初版 `cancelReservation` 只支持 RESERVED（审核中）状态取消，而且一律走 `reverseDepositPayment` 全额退款。实际业务里：
- 机票、酒店、培训课程等现实预付场景，取消都有"阶段性违约金"设计
- 展位预约的"定金"本身就是**锁资源的违约成本**，全退等于没收成本

### 对策：梯度取消规则

| 预约状态 | 取消动作 | 定金处理 | 通知文案 |
|---|---|---|---|
| `RESERVED`（审核中） | 允许 | 全额退还（原逻辑） | "定金已全额退回" |
| `SOLD`（已审核） | 允许（视为违约） | **没收定金** | "定金 ￥XXX 按违约规则不予退还" |
| `SOLD & COMPLETED` | 禁止 | - | 前端不显示取消按钮 |
| `CANCELLED / REJECTED` | 禁止（重复取消） | - | 后端 throw |

### 财务处理（SOLD 没收定金）

新增 `forfeitDepositPayment(eb)` 方法。关键考量是 `payment` 表的记录怎么调：

```java
// 应收 -= 展位原价（该展位不再计入应收债权）
java.math.BigDecimal newReceivable = existing.getReceivableAmount().subtract(boothPrice);
// 已收只保留"定金部分"：若之前还付过尾款要退回
java.math.BigDecimal newReceived = existing.getReceivedAmount().subtract(
    existing.getReceivedAmount().subtract(deposit).max(BigDecimal.ZERO)
);
// remark 拼接历史，便于财务追溯
String newRemark = oldRemark.isEmpty() ? forfeitNote : oldRemark + " | " + forfeitNote;

// 边界：单笔订单只剩这一个展位被取消
if (newReceivable.compareTo(BigDecimal.ZERO) <= 0) {
    // 避免 "receivable=0 但 received>0" 的歧义记录
    // 把记录整体标为 COMPLETED，receivable=received=deposit，作为违约金收入归档
    existing.setReceivableAmount(deposit);
    existing.setReceivedAmount(deposit);
    existing.setPaymentStatus("COMPLETED");
    existing.setRemark(newRemark + "（单笔没收定金已归档）");
}
```

### 前端配合
- `handleCancel` 按 `reservation.status` 动态切换：
  - RESERVED：warning 级别弹窗，文案平和
  - SOLD：**error 级别弹窗 + ⚠️ 标题 + 确认按钮"我已知晓，仍要取消"**
- 表格操作列给 SOLD（尾款未付清）新增红色"违约取消"按钮

### 教训
- **业务规则不能只看"能不能跑通"，还要看"有没有约束力"**。取消流程初版能跑，但违背业务本质——这种隐性问题 QA 很难发现，必须靠业务思考主动识别
- **财务字段的一致性要亲手推敲边界**：receivable 和 received 的含义、completionRate 的计算、多展位聚合 vs 单笔取消——每一种组合都要想清楚再落表
- **警告的强度要匹配操作的代价**：1000 元的违约取消和 10 元的退款用一样的 warning 弹窗是懒惰设计，必须按代价分级（warning / error / 二次输入金额确认）

## 26. 企业 Dashboard 收款进度图渲染时 `TypeError: Cannot read properties of null (reading 'length')`

### 现象
新加完企业端 Dashboard 三张图表后，企业用户登录看到："待付尾款进度"卡片**整块空白**，控制台报红：
```
TypeError: Cannot read properties of null (reading 'length')
  at Array.map (<anonymous>)
  at renderPaymentChart (index.vue:264:25)
```
其他两张图（趋势 / 饼图）正常显示。

### 原因
`renderPaymentChart` 在生成 Y 轴标签时直接调用 `r.exhibitionName.length`：
```ts
const name = r.exhibitionName.length > 10
  ? r.exhibitionName.substring(0, 10) + "…"
  : r.exhibitionName;
```
后端返回的某些预约 `exhibitionName` 是 `null`（来自历史脏数据，详见 §28），`null.length` 直接抛 `TypeError`，throw 中断了 `setOptions()`，整个图表卡片渲染中断 → 空白。

### 对策
**前端做 null-safe 防御式编程**，对所有调用字符串方法（`.length / .substring / .startsWith / .replace`）的字段做 `||` 兜底：
```ts
const labels = active.map(r => {
  const exhName = r.exhibitionName || `展会#${r.exhibitionId}`;
  const boothNo = r.boothNo || "-";
  const name = exhName.length > 10 ? exhName.substring(0, 10) + "…" : exhName;
  return `${name} · ${boothNo}`;
});
```
后端从源头治理（§28）后兜底基本不会触发，但作为最后一道防线**不撤**。

### 教训
- **聚合后端列表数据时，前端永远不能假设字段非空**——即使字段名暗示必填、即使大部分数据看起来都是齐的，历史数据 / 边界场景 / 关联失效都可能让某条记录字段为 `null`
- **抛 throw 的地方要谨慎**：图表 render 函数在循环里 throw，等于让一条脏数据炸掉整张图，付出代价远超出"显示一个占位"
- 工程化习惯：调用 `.length` 之前，IDE 装个 ESLint `@typescript-eslint/strict-null-checks` 类规则可以让这种错误编译期就显出来

## 27. Vue 模板出现 `Failed to resolve component: Tickets` 警告，UI 看似正常实则有空白

### 现象
打开企业端 Dashboard，统计卡片的图标位置**一片空白**（应该有 Tickets / Clock / CircleCheck 等图标），但页面整体没崩。F12 控制台一片黄色 warning：
```
[Vue warn]: Failed to resolve component: Tickets
[Vue warn]: Failed to resolve component: Clock
...
```

### 原因
模板里直接用了首字母大写的 element-plus 图标组件：
```vue
<el-icon class="stat-icon" :size="40"><Tickets /></el-icon>
```
但 `<script setup>` 里**没有 import**。Vue 找不到组件名时不会报错，只 warn，于是该标签被当作未知 HTML 元素渲染——浏览器看作未知标签，不显示也不抛错，**界面表现为静默缺失**。

### 对策
显式 import 模板里所有用到的组件：
```ts
import {
  Tickets,
  Clock,
  CircleCheck,
  Wallet,
  SuccessFilled,
  CircleClose
} from "@element-plus/icons-vue";
```

### 教训
- **`Failed to resolve component` 不是无害 warning**——它会导致 UI 静默缺失，比报红还坑（红的至少显眼）
- **vue-pure-admin 没全局注册 element-plus 图标**（不像有些项目用 unplugin-vue-components 自动 import），每个用到的图标都得手 import。不能假设"上一个页面写过这种语法没问题，新页面也不用 import"
- 排查思路：看到 UI 元素莫名缺失（图标 / 子组件 / 卡片），先看控制台有没有 `Failed to resolve component` 黄色 warning，**警告也算线索**

## 28. `@TableLogic` 隐式过滤：SQL 表里数据还在但 Java 拿不到，前端显示 "展会#XX" 占位

### 现象
企业 Dashboard "待付尾款进度图" 里出现 `展会#30 · A05` `展会#31 · C04` 这种诡异占位标签——明明数据库里有展会 id=30 / 31，前端却拿到 `exhibitionName = null`。第一反应是孤儿记录（exhibition 被物理删但 exhibition_booth 还在），但用普通 `LEFT JOIN exhibition` 去查，结果返回 0 行——找不到所谓的"孤儿"。

### 原因
**双重陷阱**：

1. **`Exhibition` 实体加了 `@TableLogic`**：删除是 `UPDATE deleted=1` 不是物理删除，行还在表里。
2. **`exhibitionMapper.selectBatchIds(ids)` 在 MyBatis-Plus 下会自动追加 `WHERE deleted=0`**——这是 `@TableLogic` 的隐式行为，但调用方完全感知不到。

于是：
- 普通 `LEFT JOIN exhibition` 在原生 SQL 层面不带 deleted 过滤，能 join 到 → 我的孤儿排查 SQL 返回 0 行（没有真孤儿）
- `selectBatchIds` 在 ORM 层自动加了 deleted=0，匹配不到 → `exhibitionMap.get(30)` 返回 null → vo 不被 setExhibitionName → 前端拿到 null

`exhibition_booth` 表里这些"挂在已软删展会上的预约"对企业仪表盘是**不可执行（actionable）的污染**：展会都下架了，"待付尾款"统计虚高、状态饼图被污染。

### 对策
两层治理：

**第一层：源头过滤**（`ExhibitionBoothServiceImpl.convertToVOList`）
利用 `selectBatchIds` 自动过滤的特性，反向用作"是否还活着"的判断，把挂在软删展会上的预约直接 skip：
```java
Map<Long, Exhibition> exhibitionMap = exhibitionMapper.selectBatchIds(exhibitionIds)
        .stream().collect(Collectors.toMap(Exhibition::getId, e -> e));

// 关键过滤：挂在「已软删展会」上的预约不再返回
list = list.stream()
        .filter(eb -> exhibitionMap.containsKey(eb.getExhibitionId()))
        .collect(Collectors.toList());
```
共用同一个 `convertToVOList` 的 `listByEnterpriseUser` / `listPendingReservations` 全都自动过滤；`/dashboard-stats` 计数也自动正确（待付尾款由 2 → 0）。

**第二层：清理历史占位**（SQL 脚本）
`exhibition_booth` 里挂在软删展会上的 `AVAILABLE` 占位（约 227 条，由 `initExhibitionBooths` 在创建展会时为每个 booth 写入）属于纯垃圾，物理删除：
```sql
DELETE eb
FROM exhibition_booth eb
INNER JOIN exhibition e ON e.id = eb.exhibition_id
WHERE e.deleted = 1 AND eb.status = 'AVAILABLE';
```
SOLD/CANCELLED 等真实业务记录**不删**——保留作审计痕迹（数据库层），前端通过第一层过滤不可见。

### 教训
- **`@TableLogic` 是把双刃剑**：方便（自动过滤、不丢数据），但代价是 ORM 行为与原生 SQL 行为不一致——同一个表，`mapper.selectXxx()` 看到的子集 ⊊ `SELECT *` 看到的子集
- **排查"反查为 null 但表里有数据"类问题，必须把 `@TableLogic` 列入嫌疑名单**——这种 bug 的特征就是"原生 SQL 能查到 / Java 拿不到"
- **过滤数据应在数据源头做，不是在 UI 兜底显示**。最初尝试过"前端显示 `（已下架）xxx`"方案，但已下架展会的尾款本就不该 actionable——错位填补不如源头剔除，业务语义更清晰
- **占位数据 vs 业务数据要区分对待**：`AVAILABLE` 是初始化派生数据，可清；`SOLD/CANCELLED` 是用户行为留痕，留下作审计

## 29. 删展会时直接 `deleteById`，不查关联预约——孤儿数据制造机

### 现象
管理员在"展会管理"页直接点"删除"，展会消失但 `exhibition_booth` 里挂在它上面的 RESERVED / SOLD 预约**全部留在表里**。企业再去看"我的预约"，就出现挂在不存在展会上的预约（前端显示成 §28 那种占位），统计也虚高。

### 原因
`ExhibitionService.delete()` 原本是裸的：
```java
public void delete(Long id) {
    if (exhibitionMapper.selectById(id) == null) {
        throw new BusinessException("展会信息不存在");
    }
    exhibitionMapper.deleteById(id);  // 裸删，不查关联预约
}
```
没有任何关联检查，跟 §23 "换场馆守卫"是同一类问题——业务对象之间存在外键依赖，但删除路径上没把这个依赖体现成校验。

### 对策
跟"换场馆守卫"完全对称的处理：**含未结案预约时禁止删除，只允许在所有关联预约都终态化后清理**。
```java
public void delete(Long id) {
    if (exhibitionMapper.selectById(id) == null) {
        throw new BusinessException("展会信息不存在");
    }

    // 校验是否有未结案的预约
    long activeCount = exhibitionBoothService.count(
        new LambdaQueryWrapper<ExhibitionBooth>()
            .eq(ExhibitionBooth::getExhibitionId, id)
            .in(ExhibitionBooth::getStatus, "RESERVED", "SOLD")
    );
    if (activeCount > 0) {
        throw new BusinessException(
            String.format("该展会已有 %d 条未结案的企业预约（待审核/已确认），无法删除。"
                + "请先在【预约管理】处理后再删除。", activeCount)
        );
    }

    // 终态预约（CANCELLED/REJECTED/AVAILABLE）允许随展会一起清掉
    exhibitionBoothService.remove(
        new LambdaQueryWrapper<ExhibitionBooth>()
            .eq(ExhibitionBooth::getExhibitionId, id)
    );
    exhibitionMapper.deleteById(id);  // @TableLogic 模式下实际是 UPDATE deleted=1
}
```
注意 `deleteById` 在 `@TableLogic` 下变成 `UPDATE deleted=1`，但守卫照样起作用——校验逻辑跟"硬删 / 软删"无关。

### 教训
- **业务对象之间的依赖关系，必须在所有"修改这个对象"的路径上都对称地校验**：换场馆要校验、删展会也要校验、批量导入也要校验……漏一个就会成为脏数据入口
- **业务约束 ≠ 数据库外键约束**。数据库 FK 是兜底，但抛出来的 SQL 错误对用户太底层；Service 层的业务校验才能给出"该展会已有 X 条未结案预约"这种贴近业务的错误信息
- **守卫要早写，不是出问题再补**——这次出问题是因为先有 §28 的"展会#XX 占位"，反推回来才发现根因之一是 §29。先治标（占位过滤）后治本（删除守卫）也能成立，但理想路径是写删除接口时就自带守卫

## 30. 公开门户 Hash 路由模式下访问 `/expo` 全部跳登录

### 现象
做完公开门户后，浏览器输入 `http://localhost:8848/expo` 想访问展会列表，结果地址栏变成 `http://localhost:8848/expo#/login`，停在登录页。把 URL 改成 `http://localhost:8848/#/expo` 才能正常访问。

### 原因
项目用的是 `createWebHashHistory`（hash 模式），URL 结构是 `域名/[base path]#[router path]`：
- 输入 `localhost:8848/expo`：vite dev server 把 `/expo` 当成静态资源路径处理（找不到 → 返回 index.html），然后 vue-router 解析 hash 部分（空），从 `/` 启动；由于路由守卫发现未登录、目标也不在白名单，跳转到 `/login`，hash 变成 `#/login`
- 正确格式 `localhost:8848/#/expo`：pathname 是 `/`，hash 是 `/expo`，vue-router 解析后正常进入展会列表

### 对策
1. 文档与对外链接全部用 `#/` 前缀：`http://localhost:8848/#/expo`
2. 测试 / 演示前固定一个口诀："**先 `/#/`，再 `/expo`**"
3. 如果想去掉 `#`（更优雅的 SEO/URL），需要切换到 `createWebHistory` History 模式，但要求 Nginx 配 `try_files $uri $uri/ /index.html;` 兜底，否则用户刷新子路由会 404

### 教训
- **Hash 模式下，"路径在 # 前面"是错误链接**——这种 URL 不会经过 vue-router，是 vite/服务器层的 404 行为
- 教别人访问页面时**永远附带完整 URL** 而不是只说"访问 /expo 路径"，避免对方把 URL 输错

## 31. 公开门户三层鉴权白名单不对齐，访客接口 401

### 现象
公开门户 `/expo` 列表页打开后**白屏**，F12 看 Network：`GET /api/public/exhibitions` 返回 **401 Unauthorized**，前端 axios 响应拦截器把它当成"登录过期"，强制把游客踢回登录页。

### 原因
"未登录可访问"这件事需要**三层放行同时生效**，少一层就报错：

| 层 | 生效位置 | 现象 |
|---|---|---|
| **后端 JWT 拦截器** | `WebConfig#addInterceptors` 的 `excludePathPatterns` | 没加 → 后端直接 401 |
| **前端 axios 请求拦截器** | `PureHttp#beforeRequestCallback` 的 `whiteList` | 没加 → 请求带不上 token 但前端不知道，仍正常发；后端 401 后前端还会再 logout |
| **前端路由守卫** | `router.beforeEach` 的 `whiteList` + `isInPublicPortal` | 没加 → 访问 `/expo` 直接被守卫拦回 `/login`，请求都发不出去 |

我第一次只配了 JWT 拦截器和路由守卫，**漏掉了 axios 请求白名单**——结果接口确实通了，但前端拦截器看到没 token 又抢着加了一层 logout 跳转。

### 对策
三层白名单设计成"前缀对齐"：
- 后端：`/api/public/**`
- 前端 axios：`/api/public/`（startsWith 判断）
- 前端路由守卫：`/expo`（startsWith 判断 + 单独抽 `isInPublicPortal` 函数）

注释里**显式标注**"和另外两层联动"，新人改一处会记得改另外两处。

### 教训
- **任何"无需登录"的功能都是分布式协作问题**，不能只想着后端放行就够了
- 三层白名单的**前缀**最好对应同一个业务概念（"public"），便于一眼看出归属
- 前端 axios 拦截器的白名单**不光是为了让请求发出去**，更是为了告诉拦截器"这条请求的 401 不是登录过期，别跳登录"

## 32. SQL `IFNULL(field, value)` 不替换空字符串，演示数据脚本看似跑成功实则没生效

### 现象
写了一个 demo 数据脚本给所有展会按关键词补 `highlights` 看点：
```sql
UPDATE exhibition
SET highlights = IFNULL(highlights, CONCAT_WS(CHAR(10), '看点1', '看点2', ...))
WHERE name LIKE '%汽车%';
```
脚本执行无报错，影响行数也是预期的。但前端详情页"展会看点"区块**完全不渲染**，因为 `splitHighlights` 在后端拆出来是 `[]`。

### 原因
`IFNULL(a, b)` 的语义是 **"a 是 NULL 才返回 b，否则返回 a"**。

但我执行迁移脚本时给 `highlights` 字段加默认值是空字符串 `""`（不是 NULL）：
```sql
ALTER TABLE exhibition ADD COLUMN highlights TEXT NOT NULL DEFAULT '';
```

所以 IFNULL 永远不会被触发——所有现有展会的 `highlights` 都是 `""`，不是 NULL，IFNULL 把它当作"已有值"原样返回。前端拿到 `""` 走 `splitHighlights` 拆完得到空数组，看点区不渲染。

### 对策
修复脚本把判空逻辑改成显式：
```sql
UPDATE exhibition
SET highlights = CONCAT_WS(CHAR(10), '看点1', '看点2', ...)
WHERE (highlights IS NULL OR highlights = '')
    AND name LIKE '%汽车%';
```

或者用 `COALESCE(NULLIF(highlights, ''), '默认值')`：把 `""` 先转成 NULL 再 COALESCE。

### 教训
- **SQL 的 NULL 和空字符串是两回事**，UI 层可能都显示空白，但底层判定逻辑完全不同
- `NOT NULL DEFAULT ''` 这种字段加了**伪安全感**——以为字段有值就能用，实际等于 NULL 但绕过了 NULL 检查
- 写 demo 数据脚本要**先验证字段当前默认值**，不能想当然按"未填即 NULL"假设
- 一个普适的检查模板：`WHERE (col IS NULL OR col = '' OR col = '0')` 三件套，覆盖所有"伪空"

## 33. venue 表共用一条记录，UPDATE 修 city 永远修不干净

### 现象
公开门户列表 / 详情页显示城市错乱：
- 泰国国际食品博览会 → "胡志明"（应曼谷）
- 日本东京机械展览会 → "胡志明"（应东京）
- 德国汉诺威工博 → "巴黎"（应汉诺威）

写了三轮 SQL UPDATE 修 `venue.city`：
- fix1：按 `venue.name LIKE '%曼谷%'` 改 → 没匹配上（venue 表 name 是泛称"国际会展中心"）
- fix2：用 `UPDATE venue v JOIN exhibition e ON e.venue_id = v.id` 按展会名反推 → **改完之后又错了，错位换了个方向**

每轮修复都让一部分展会城市变对、另一部分变错。

### 原因
**根本原因是数据建模缺陷**：`venue` 表里 venue 数量 < `exhibition` 数量，**多个展会共用同一条 venue 记录**：

```
venue#4 ──┬── exhibition#13 (泰国食品博览会)
          ├── exhibition#27 (越南胡志明工业自动化展)
          └── exhibition#41 (日本东京机械展览会)
```

`venue#4` 的 `city` 字段只有一个值，永远不可能同时是"曼谷"+"胡志明"+"东京"。SQL 多条 UPDATE 顺序执行，**最后一条赢**，导致前面更新的展会被覆盖。

### 对策
**不再依赖 venue.city**，在后端 VO 装配时按展会名解析城市：
```java
private static final String[][] CITY_KEYWORDS = {
    {"汉诺威", "汉诺威"}, {"CES", "拉斯维加斯"}, {"莫斯科", "莫斯科"},
    {"东京", "东京"}, {"巴黎", "巴黎"}, {"曼谷", "曼谷"}, {"泰国", "曼谷"},
    {"北京", "北京"}, {"上海", "上海"}, {"广州", "广州"}, ...
};

private String resolveCity(Exhibition e, Venue venue) {
    // 1. 优先按展会名匹配关键词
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

把所有 VO 装配处的 `venue.getCity()` 全替换成 `resolveCity(exhibition, venue)`，一次改动、全局生效，原始 venue 表保持不动。

### 教训
- **改数据 vs 改代码的权衡**：数据建模有缺陷时，改代码（加解析层）往往比改数据（重构表 / 拆 venue）更划算，特别是**演示项目 / 不能动 schema 的场景**
- **fallback 链**是处理脏数据的银弹：N 层兜底，前面层有效就用，全失败用最后兜底，整条链不会返回 null
- **关键词表独立成 `static final` 数组**，扩展时只动数据不动代码逻辑，前端无感知
- 类似套路适用于：从地址里抽省/市/区、从手机号抽运营商、从 email 抽域名分类等"非结构化字段抽结构信息"场景

## 30. 管理员注册的安全设计——从「不能注册」到「注册+审核」

### 现象
公开门户上线后发现登录页有"管理员注册"按钮，任何访客都能在公网上自助注册一个具备 `*:*:*` 全权限的管理员账号，立即登录即可操作平台所有数据。这是非常严重的越权风险。

### 原因
项目初期 `register()` 方法是为了快速跑通注册流程而做的「最小可用版」：
1. 没有设 `status` 字段（所以默认 NULL，登录时也没校验，等于自动激活）
2. 没有设 `role`，只设了兼容字段 `roles="admin"`，使新注册的人在前端拿到 `["admin"]` 的角色，跟超管 `admin/admin123` 同权
3. 前端登录页和企业注册按钮并列展示了"管理员注册"，没有任何提示或限制

这是「演示先行、安全后补」常见的技术债。

### 对策（最终方案：注册 + 超管审核工作流）

讨论了 4 个方案：

| 方案 | 说明 | 评价 |
|---|---|---|
| A 移除入口 | 公网不开放管理员注册，只能由超管在数据库 / 后台手动加 | 安全最高，但用户体验最差 |
| B 邀请码 | 注册要先输一次性邀请码 | 工作量大、引入额外管理面 |
| C 硬编码密钥 | yml 配置一个 secret，注册要填对 | 安全性低（密钥泄露即破防）、反模式 |
| D 注册 + 审核 | 注册即 PENDING，超管审核通过才能登录 | **最终方案**，平衡安全与体验，且与项目其他状态机风格一致 |

### 落地分四层

**1. 数据层**：`sys_user` 加三个字段
- `is_super TINYINT(1)`：区分超级管理员和普通管理员，仅超管能审核（防普通管理员互审）
- `reject_reason VARCHAR(500)`：拒绝原因（REJECTED 状态时填充，复申时回显）
- `approved_by VARCHAR(50)` + `approved_time DATETIME`：审计字段

种子 `admin` 账号 UPDATE 为 `is_super=1, status='ACTIVE'`，作为唯一初始超管。

**2. 注册层**：`UserServiceImpl.register()` 改造
```java
user.setRole("ADMIN");
user.setStatus("PENDING");   // 关键：默认待审核
user.setIsSuper(0);           // 公网注册的不可能是超管
```

**3. 登录层**：`UserServiceImpl.login()` 加状态校验
```java
String status = user.getStatus();
if (status != null) {
    switch (status) {
        case "PENDING":  throw new BusinessException("您的管理员注册申请正在审核中…");
        case "REJECTED": throw new BusinessException("申请已被拒绝：" + user.getRejectReason());
        case "DISABLED": throw new BusinessException("账号已被禁用…");
        // ACTIVE 或 NULL 正常放行（NULL 兜底兼容老数据）
    }
}
```

关键细节：**密码错误的提示故意模糊化**为"用户名或密码错误"避免用户名枚举攻击；但 status 拦截要给明确文案，因为这种场景下账号确实存在、用户需要知道下一步该做什么。

**4. 审核层**：新建 `AdminApprovalController` + Service
- `GET /api/admin-approval/page?status=PENDING`：列表（带分页、关键词搜索、状态筛选）
- `POST /api/admin-approval/approve/{id}`：通过，写审计
- `POST /api/admin-approval/reject/{id}`：拒绝，必须填原因

权限校验集中在 `ensureSuper(operator)` 工具方法：所有写操作都先调一次。校验逻辑放 Service 而不是 Controller 层，是因为**拦截器/AOP 这类配置易漏，而 Service 内代码强校验最难绕过**——双闸门思想。

### 关键陷阱

1. **status NULL 兼容**：迁移 SQL 必须先把现有用户 `status` 兜底为 ACTIVE，否则升级后所有老账号瞬间登不进去（包括开发自己）。
2. **审核幂等**：`approve()` 和 `reject()` 都要校验 `status='PENDING'`，已审过的不能再审。否则审计字段会被"反复点击"覆盖成最后一次的审核人。
3. **不能审自己**：超管 `id == target.id` 时直接抛错。虽然超管 status 本来就不会是 PENDING（理论不会触发），但留个防御保险。
4. **前端浅层 + 后端深层双闸门**：菜单 `roles=['admin']` 让所有管理员能看到"管理员审核"页面，但操作时由后端 `ensureSuper` 把关。这种"轻前端、重后端"的安全分层是项目惯用模式——前端只做引导和过滤，永远不能作为安全屏障。

### 教训
- **任何「公网即可获得高权限」的设计都是定时炸弹**，毕设演示时容易被忽略，但答辩老师可能问"安全考虑"
- **状态机可以套用**：本项目展位预约（AVAILABLE→RESERVED→SOLD/REJECTED）和管理员审核（PENDING→ACTIVE/REJECTED）是同一套思路，复用同一种 UI/数据结构
- **审计字段（who/when/why）一开始就要加**，事后补很麻烦
- **文案精确度也是安全的一部分**：登录失败时区分"密码错"和"待审核"看似简单，实则关系到信息泄漏（前者）和用户体验（后者）的平衡

---

## 31. 历史展会复制功能体检：5 处隐藏问题修复

### 现象
功能 UI 看似正常工作，但深入审计代码发现 5 个不同严重程度的问题：

1. **校验抛错**：表单校验失败时控制台冒红，未捕获 Promise rejection
2. **复制无反馈**：成功后用户看不到新展会去哪了，以为没成功
3. **死按钮**：参展企业卡片里有个"查看详情"按钮，没绑任何事件
4. **后端丢字段**：`copyFromHistory` 只 set 基础字段，遗漏 `venueId / typeId / bannerImage / registrationStatus / registrationDeadline`
5. **付款状态二态判断**：只用 `received > 0` 判断已付/待付，忽略"部分付款"中间态

### 原因

**问题 1**：Element Plus `validate()` 校验失败时是 reject Promise，而非返回 `false`。原代码：
```ts
const valid = await formRef.value?.validate?.();
if (!valid) return;  // 永远走不到，validate 失败已经抛错了
```

**问题 2**：业务流跨页面（A 页操作 → 资源落在 B 页），但无明确跳转引导，用户认知断层。

**问题 3**：典型"占位 UI"，开发时打算实现忘了；答辩这种细节会被抓。

**问题 4**：原代码用一长串 `setName/setLocation/...` 容易遗漏字段；前端复制弹窗又没暴露场馆/banner 等字段，导致复制后：
- 没场馆 → 不会触发 `initExhibitionBooths` → 公开门户预约直接断
- 没 banner → 公开页缩略图变默认占位
- 没报名状态 → NULL → 预约逻辑可能误判

**问题 5**：早期数据库没有应收金额字段，只能用 `received > 0` 二态判断；后来 `ParticipationVO` 加了 `receivableAmount`，但前端没升级判断逻辑。

### 对策

| 问题 | 修复 |
|---|---|
| 校验抛错 | `await validate().catch(() => false)` 兜底 |
| 无反馈 | `ElMessageBox.confirm` + `router.push("/exhibition/current")` 明确引导跳转 |
| 死按钮 | 直接删除（展开行已展示全部信息，按钮冗余） |
| 字段丢失 | 后端用 `BeanUtils.copyProperties(saveDTO, exhibition)` 一次性拷贝 + 对 `venueId/typeId/bannerImage` 三字段判 null fallback 到 history 实体 |
| 二态判断 | 升级为三态：已付清（received≥receivable）/ 部分付款（0<received<receivable）/ 待付款（received=0）；应收为 0 时降级到旧二态保护历史数据 |

### 沉淀

- **`el-form.validate()` 永远要套 catch**：Element Plus 的设计（对比 ant-design-vue 返回 boolean），项目里所有 `validate` 调用都该自查一遍
- **跨页业务流要主动引导**：A 页操作创建的资源落到 B 页时，不能只 toast 让用户自己找，要么自动跳转要么 `confirm` 询问跳转
- **`BeanUtils.copyProperties` + 显式 fallback** 是处理"DTO 字段不全"的稳妥模式：先批量拷贝，再针对必要字段判 null 从源对象继承，比手写一长串 setter 容易遗漏强多了
- **二态 → 三态升级**是常见数据维度演进：原来只有"是/否"，后来有了精确度量字段就要拓展到"完成/部分/未开始"。但代码要兼容两套数据——升级前的库可能没填新字段，需要"应收为 0 时降级到旧二态"这种 fallback
- **"复制"语义的完整性**：复制不只是基础字段，所有可继承字段都应有合理默认值，否则就不叫"复制"而叫"创建"了

## 26. 字段语义复用：`remark` 同时承担"后台备注"和"公网简介"两种身份

### 现象

公开门户展会详情页的「关于本届展会」区块，所有展会展示的内容**高度雷同**——大量展会都是同一段"本届展会是行业内极具影响力的专业盛会..."。后台运营在编辑展会时填的"备注"内容，会**原封不动**地展示给所有公网访客。

### 原因

`PublicExhibitionServiceImpl.detail()` 直接把 `exhibition.remark` 字段塞给 `PublicExhibitionDetailVO.description`：

```java
vo.setDescription(exhibition.getRemark());
```

历史成因是 MVP 阶段图省事，没拆字段；初版种子数据脚本里也用同一段模板文案批量填了所有展会的 `remark`，导致看起来"全是 AI 生成的废话"。

更深层的隐患：
1. `remark` 在表单上的文案是"备注"，运营会把内部信息（如"老板说要重点跟进"、"该客户欠款 5w"）写进去，**直接泄露到公网**。
2. 字段语义模糊：备注、简介、公网描述、内部说明全都挤在一个字段，未来任何一方想扩展功能（比如简介加 Markdown 渲染、备注加 @ 提醒）都会互相打架。

### 对策（字段语义重构 + 数据迁移 + 向后兼容）

**1. 实体层拆字段**

`Exhibition` 新增 `description TEXT`，与 `remark` 解耦：

```java
/** 备注（仅后台内部可见，不公开展示） */
private String remark;

/** 公网简介（公开门户详情页「关于本届展会」展示） */
private String description;
```

`SaveDTO` / `UpdateDTO` / `VO` 同步加字段；`update()` 显式 `setDescription/setHighlights/setActualAttendance`，避免"新增能填、编辑保存后丢"的诡异 bug。

**2. SQL 幂等迁移 + 老数据回填**

`migration-add-exhibition-description.sql`：
- 用 `INFORMATION_SCHEMA.COLUMNS` 判断列是否存在，幂等 `ALTER TABLE`
- 把存量 `remark` 内容回填到 `description`（仅当 `description` 为空），保证升级当下页面不会突然空白

**3. 代码层 fallback 保兼容**

`detail()` 的取值优先级：

```java
String desc = exhibition.getDescription();
if (desc == null || desc.isEmpty()) {
    desc = exhibition.getRemark();  // 老数据兜底
}
vo.setDescription(desc);
```

迁移脚本没跑、或新展会暂时没填 description 时，仍能展示老的 remark，逐步切换无停服窗口。

**4. 表单层加文案护栏**

后台编辑表单：
- "公网简介"标 **⚠️ 此字段会公开展示** 的红字提示
- "备注"改名"后台备注"，提示"仅后台可见，不会出现在公开门户"
- 顺手补上 `highlights` / `actualAttendance` 两个之前只能 SQL 改的字段，让"种子数据"升级为"完整 CRUD 功能"

### 沉淀

- **字段复用是技术债的常见来源**：MVP 阶段省一个字段，后期就要还"语义混淆 + 数据迁移 + 兼容代码"三笔利息。能拆就早拆，TEXT 字段又不贵。
- **数据库迁移要做到三件事**：（1）DDL 幂等；（2）老数据回填，避免上线瞬间页面空白；（3）代码层做 fallback，让前后两套数据共存的窗口期可以平滑过渡。
- **公开 vs 内部字段必须物理隔离**：任何会展示给非授权用户的字段，命名上要明确（`public_*` / `description` / `summary`），表单上要加红字提示，code review 时也要把"这字段会到公网吗"作为固定 checkpoint。
- **表单是数据治理的最后一道闸**：哪怕后端解耦了字段，如果表单文案误导（写"备注"实际公网展示），运营依旧会踩坑。**文案 = UI 契约**，要和字段语义严格对齐。

## 32. 历史展会数据不完整：参展企业数为0、收款为0

### 现象
历史展会管理页面显示"展会概况：0家企业 | 总面积0㎡ | 收款¥0"，但这些展会应该有完整的参展记录和收款数据。

### 原因
1. **数据表分离**：系统中 `exhibition_booth` 表记录展位预约状态，`participation` 表记录参展汇总，`payment` 表记录收款。三张表数据需要同步。
2. **历史数据缺失**：之前只更新了 `exhibition_booth` 表的展位状态，但没有同步创建 `participation` 和 `payment` 记录。
3. **前端数据来源**：历史展会页面的"展会概况"统计是从 `participation` 表聚合的，而不是 `exhibition_booth` 表。

### 对策
1. **定位数据来源**：通过 grep 搜索 `totalEnterprises` 找到后端 `ExhibitionServiceImpl` 中的统计逻辑，确认数据来自 `participation` 表。
2. **补充 participation 记录**：为历史展会插入参展记录，包含企业名称、展会名称、展位面积、已收金额等字段。
3. **补充 payment 记录**：为历史展会插入收款记录，包含应收金额、已收金额、完成率、付款状态等字段。
4. **清理脏数据**：删除展会名称为纯数字（如 `1`、`222`、`435`）的无效记录，将占位企业名称（如 `汽车企业`）更新为真实企业名称。

### 技术要点
1. **MySQL 中文编码**：命令行执行包含中文的 SQL 时，需要使用 `chcp 65001` 切换到 UTF-8 编码，并在 mysql 命令中加 `--default-character-set=utf8mb4` 参数。
2. **批处理文件执行**：复杂的多语句 SQL 建议写入 `.sql` 文件，通过 `mysql < file.sql` 方式执行，避免命令行解析问题。
3. **数据一致性**：修改业务数据时，需要同时更新所有关联表（exhibition_booth、participation、payment），确保各模块显示一致。

### 教训
- **数据模型理解**：修改数据前要先理解系统的数据流向，搞清楚前端展示的数据来自哪张表、哪个接口。
- **多表同步**：业务数据往往分散在多张表中，修改时要考虑所有关联表的同步更新。
- **脏数据清理**：测试过程中产生的脏数据（纯数字名称、占位符等）要及时清理，避免污染统计结果。

## 33. 命令行 MySQL 连接与后端应用连接的数据库不一致

### 现象
通过命令行执行 SQL 更新展会时间字段后，刷新页面发现数据没有变化，展会时间仍然显示为空。

### 原因
1. **连接方式不同**：命令行默认使用 `root@localhost` 连接，而后端 Spring Boot 应用使用 `springboot_user@[::1]`（IPv6 本地地址）连接。
2. **MySQL 用户隔离**：MySQL 的用户权限是按 `用户名@主机` 组合授权的，`root@localhost` 和 `springboot_user@[::1]` 可能连接到不同的数据库实例或有不同的权限。
3. **验证方法缺失**：执行 SQL 后没有在同一连接中验证数据是否真正更新。

### 对策
1. **统一连接方式**：排查数据库问题时，先读取 `application.yml` 获取后端使用的数据库连接配置（主机、端口、用户名、密码）。
2. **使用相同用户**：尽量使用与后端应用相同的数据库用户执行 SQL，确保操作的是同一个数据库。
3. **即时验证**：执行 UPDATE 后立即执行 SELECT 验证数据是否更新成功，不要等到刷新页面才发现问题。

### 技术要点
```bash
# 查看 MySQL 当前连接信息
mysql> status;

# 使用指定用户连接
mysql -u springboot_user -pspringboot123 -h ::1 enterprise_exhibition_system

# 验证更新结果
mysql> UPDATE exhibition SET start_time = '2026-05-01' WHERE id = 16;
mysql> SELECT id, name, start_time FROM exhibition WHERE id = 16;
```

### 教训
- **环境一致性**：调试时要确保使用的环境（数据库连接、用户、主机）与应用运行时一致。
- **即时反馈**：数据库操作后要立即验证结果，不要假设"执行成功就是更新成功"。
- **配置优先**：遇到"改了没生效"的问题，第一时间检查配置文件，确认连接的是同一个数据库。

## 34. Jakarta Validation 导入 `Length` 导致 DTO 编译失败

### 现象

后端构建时报错：

```text
java: 找不到符号
符号: 类 Length
位置: 类 com.enterprise.exhibition.auth.dto.EnterpriseRegisterDTO
```

同类错误还出现在 `LoginDTO` 和 `RegisterDTO` 中。

### 原因

三个 DTO 文件中导入了：

```java
import jakarta.validation.constraints.Length;
```

但 `Length` 不是 Jakarta Bean Validation 标准注解，`jakarta.validation.constraints` 包下没有这个类。Spring Boot 3 使用 Jakarta Validation 体系，因此这个导入会直接导致编译失败。

### 对策

改用 Jakarta 标准注解 `@Size`：

```java
import jakarta.validation.constraints.Size;

@Size(min = 8, max = 18, message = "密码长度在 8 到 18 个字符")
```

本次已修复：

- `src/main/java/com/enterprise/exhibition/auth/dto/EnterpriseRegisterDTO.java`
- `src/main/java/com/enterprise/exhibition/auth/dto/LoginDTO.java`
- `src/main/java/com/enterprise/exhibition/auth/dto/RegisterDTO.java`

### 教训

- **Jakarta 标准注解优先**：长度校验优先使用 `@Size`，不要误把 Hibernate Validator 的扩展注解当成 Jakarta 标准注解。
- **看包名定位问题**：如果报“找不到符号”，先看 import 包路径是否真实存在。
- **DTO 校验修改后必须编译验证**：注解类名错误属于编译期错误，IDE 构建能第一时间发现。
