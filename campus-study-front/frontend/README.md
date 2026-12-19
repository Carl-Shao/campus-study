# 校园自习座位预约 · Web 前端

Vue 3 + TypeScript + Vite + Pinia + Vue Router + Naive UI（深色金色主题）+ ECharts + three.js。
对接后端网关（Spring Cloud Gateway，`/api/**`），覆盖 user / seat / reservation / notification / statistics 五个模块的全部对外接口。

## 一、怎么跑起来

### 1. 随 docker compose 一起部署（生产）

把本目录放到后端仓库根目录下（`frontend/`），在你现有的 `docker-compose.yml` 里加一个服务（也可直接参考 `docker-compose.frontend.yml`）：

```yaml
  web:
    build: ./frontend
    ports: ["3000:80"]
    environment:
      GATEWAY_URL: http://gateway:8080   # compose 网络里网关的服务名和端口
    depends_on: [gateway]
```

浏览器访问 `http://localhost:3000`。nginx 负责静态资源，并把 `/api/` 原样转发给网关，所以前端和接口同源，不存在跨域问题。

### 2. 本地开发

```bash
npm install
cp .env.example .env.local     # 默认网关 http://localhost:8080
npm run dev                    # http://localhost:5173，/api 由 Vite 代理到网关
```

没有启动后端时可以用自带的模拟网关（接口、状态码、错误码、信用/预约规则与真实后端一致，座位取自 seat 服务的 `schema.sql`）：

```bash
npm run mock                   # 8080；管理员 admin / Admin12345，学生 student01 / Passw0rd!
MOCK_OFFSET_HOURS=9 npm run mock   # 把模拟服务器时间拨快 9 小时，夜里也能调试开放时段内的流程
```

### 3. 其他命令

```bash
npm run typecheck   # vue-tsc 严格类型检查
npm test            # 30 个单元测试：时间/时段策略/预约状态机/信用规则/统计聚合/建筑几何还原
npm run build       # 类型检查 + 生产构建
```

## 二、页面与接口对照

| 页面 | 路由 | 角色 | 使用的接口 |
|---|---|---|---|
| 登录 / 注册 | `/login` `/register` | 游客 | `POST /auth/login` `POST /auth/register` |
| 选座预约 | `/booking` | 学生 | `GET /seats` `GET /reservations/occupancy?slot=` `POST /reservations` `GET /reservations` |
| 我的预约 | `/reservations` | 学生 | `GET /reservations`（分页，加载更多） `POST /reservations/{id}/check-in` `…/cancel` `…/leave` |
| 消息中心 | `/notices` | 学生 | `GET /notifications` |
| 信用与账号 | `/account` | 学生 | `GET /users/me` `POST /auth/logout`，信用规则说明 |
| 运营总览 | `/admin` | 管理员 | `GET /admin/statistics` `GET /admin/users`（全量） `GET /seats` `GET /reservations/occupancy` |
| 使用分析 | `/admin/analytics` | 管理员 | `GET /admin/statistics`（趋势/排名/房间×时段热力/座位热力图）`GET /admin/statistics/heatmap`（明细，服务端分页） |
| 座位管理 | `/admin/seats` | 管理员 | `GET /seats` `PUT /admin/seats/{id}/maintenance`（单个/批量） |
| 用户管理 | `/admin/users` | 管理员 | `GET /admin/users`（分页） `PUT /admin/users/{id}/blacklist?blocked=` |

后端没有的能力前端没有做：改密码、管理员查看全部预约、通知时间戳/已读状态、通知分页等。

## 三、业务规则在前端的落点

- **时段**：整点、未来 7 天（169 个）；固定按 `Asia/Shanghai` 展示和判断，与后端开放时间判断一致（`utils/time.ts`、`utils/slots.ts`）。
- **开放时间**：按房间的 `openTime/closeTime` 置灰，支持跨午夜；闭馆时段不展示（`isOpenAt`）。
- **座位状态**：某时段是否被占以 `occupancy` 为准，叠加 `MAINTENANCE`、房间停用、闭馆、我自己的预约；多选时段取并集。
- **预约**：后端一次一个整点时段，多选时段逐个提交，结果按时段展示（部分成功也能看清）。每个时段单独签到，弹窗里会提示。
- **签到/取消/离座**：按钮是否可点与后端状态机一致（签到窗口 `[slot, deadline)`），不能点时说明原因；倒计时用响应头 `Date` 校准过的**服务端时间**。
- **信用**：初始 100、扣分 10/15/20、低于 60 拉黑、签到清零连续违约；页面会算“下次扣多少 / 再违约几次被拉黑”。签到/违约的信用变更经 outbox 异步生效，前端延迟 4s、10s 各刷新一次账号。
- **登录失败**：后端 401 文案是“请重新登录”，登录页改为“用户名或密码错误”；其他页面 401 → 清会话并回到登录页（保留跳转地址）。

## 四、座位图是怎么来的

后端只给座位坐标 `(posX, posY)`、朝向 `rotation`、桌组 `lineNo`。`utils/building.ts` 从这些数据**反推**出楼栋 → 楼层 → 自习室 → 桌子：
座位朝向指向桌子，同一 `lineNo` 是一排，相向两排合成长桌/小组桌，环形一圈是圆桌，同向课桌的朝向一侧画讲台。
所以新增楼栋、调整座位坐标都不用改前端。2D 用 Canvas，3D 用 three.js（InstancedMesh，1000+ 座位流畅），3D 模块按需加载。

## 五、目录结构

```
src/
  api/          接口定义（与后端 DTO 一一对应的类型）、axios 实例、错误码
  stores/       Pinia：auth / catalog(座位) / bookings / notices / stats / usersAdmin
  utils/        time、slots(策略镜像)、booking(状态机)、credit、building(几何还原)、stats、jwt、clock
  composables/  useNow(服务端时间)、usePolling、useOccupancy、useBookingActions
  components/   seat/(FloorCanvas、BuildingScene、SeatStage)、booking/、charts/、common/
  layouts/      AppShell（顶栏 + 角色导航 + 轮询）
  views/        auth/ student/ admin/ error/
  styles/ theme/  设计令牌与 Naive UI 主题
tests/  mock/  Dockerfile  nginx.conf
```

## 六、对后端的几点观察（前端已做兼容，建议顺手改）

1. **`GET /admin/statistics` 一定返回“座位×时段”全部明细**（每格带完整 Seat）。1126 座位 × 24 小时 ≈ 2.7 万条、十几 MB；7 天更大。前端默认只查当天，收到后立刻归约成几张小表，并在大范围时提示。建议加 `include=rooms,violations` 之类的参数，或单独提供房间级聚合接口。
2. **统计的开放时长不区分闭馆时段**（`Usage.hour` 只看当前时间），夜里使用率会被摊薄。前端按房间开放时间把闭馆时段排除在分母之外。
3. **`seats.status = OCCUPIED` 没有任何代码写入**，只在种子数据里出现，而且不阻止预约。前端不把它当占用，占用以 `occupancy` 为准。
4. **通知没有时间、已读状态、分页**；`CHECK_IN`/`PENALTY` 也不进收件箱。前端已读状态只存本机浏览器。
5. **座位设为保修不会取消已有预约**，管理页弹窗里已明确提示。
6. **`CHECKED_IN` 不离座就不会自动结束**（只有 `RESERVED` 会超时），前端在时段结束后提示“请点击离座”。
7. 登录失败的 401 文案是“请重新登录”，建议后端给登录接口单独的错误信息。
