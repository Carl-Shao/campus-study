# 校园自习平台

Java 17、Spring Boot 3.3.5、Spring Cloud 2023.0.3、OpenFeign、MyBatis。一个 Maven 工程包含共享库 core、网关和五个独立的业务服务。数据库采用 H2 文件模式。重启后，用户、预约、通知和扣分记录都保留。

## 在 WSL 启动

下载发布压缩包，在 WSL 的 Linux 目录解压。需要 Java 17、Python 3 和 unzip。以 Ubuntu 为例，缺少工具时运行 `sudo apt install openjdk-17-jre-headless python3 unzip`。发布包内的 lib 目录含预编译服务，首次启动无需下载 Maven 依赖。

```bash
unzip campus-study.zip
cd campus-study
read -rsp '设置初始管理员密码（8～72 字节）: ' ADMIN_PASSWORD; echo
export ADMIN_PASSWORD
python3 run_local.py
```

等终端显示 `Services listening`。网关地址为 `http://127.0.0.1:8080`。在另一个 WSL 终端进入同一项目目录，用同一密码运行验收脚本。

```bash
read -rsp '管理员密码: ' ADMIN_PASSWORD; echo
export ADMIN_PASSWORD
python3 smoke.py
```

管理员用户名为 `admin`。初次创建后，数据库中的密码生效。公开注册只会创建学生。冒烟脚本使用随机学生和独立测试自习室，保留测试数据。按 Ctrl+C 停止本次启动的六个进程。日志在 `.local/logs/`，数据库在 `.local/data/`。若端口已占用，可在启动时设置 `PORT=9080`，并在验收时设置 `BASE_URL=http://127.0.0.1:9080`。本地模式使用网关端口与其后第 21～25 个端口，适用于单人开发机；本机其他进程也能访问内部接口。

### 验证超时释放

停止普通实例后，在独立的数据目录运行下列命令。保留前面导出的管理员密码。验收脚本会通过管理员接口把签到宽限临时改为 8 秒，等候超时后核对信用分从 100 降至 90、超时通知、违约排行及同座位重新预约，最后恢复默认值。尽量避开整点前最后半分钟，以免测试执行过程中跨时段。

```bash
CAMPUS_STATE="$PWD/.timeout-demo" python3 run_local.py
# 在另一个已导出 ADMIN_PASSWORD 的终端执行
TEST_TIMEOUT=1 python3 smoke.py
```

### 修改源码后运行

在装有 JDK 17 与 Maven 3.9 的 WSL 中执行 `mvn clean package`，再运行 `python3 run_local.py`。启动器优先使用各模块 target 目录的新 JAR。默认项目使用 Maven Central。

### 使用 Docker Compose

WSL 已配置 Docker Engine 与 Compose v2 时，也可在项目根目录执行以下命令。此方式从源码构建，首次构建需要联网拉取镜像和 Maven 依赖。无需在 WSL 安装 Java 或 Maven。

```bash
# 已 export ADMIN_PASSWORD
docker compose up --build -d
docker compose logs -f gateway
# 停止服务并保留卷
docker compose down
```

Compose 仅发布网关到本机 8080，其他服务使用 Compose DNS 通信。四个有状态服务各有自己的数据卷，statistics 通过 Feign 读取数据。

## 模块与调用

| 模块 | 负责的对象与行为 |
| --- | --- |
| core | 共享登录人参数解析、业务错误处理及common/dto 下的跨服务契约 |
| gateway | 路由白名单，向 user 验证 Bearer 令牌，将可信用户 ID 传入业务服务，校验管理员路由 |
| user | 注册、登录、会话、信用分、手工黑名单、低信用自动拉黑，向 notification 发黑名单提醒 |
| seat | 管理校区 → 楼栋 → 楼层 → 自习室 → 座位，内置两个示例座位；管理员可新增完整座位地址 |
| reservation | 校验资格与座位，创建预约，处理签到、取消、超时释放，向 user 发扣分请求，向 notification 发预约与超时消息 |
| statistics | 按整点时段联查 seat 和 reservation，返回逐座位热力数据、自习室利用率和违约排行 |
| notification | 提供 Feign 写入端点，按事件编号去重；学生通过网关查看自己的站内信 |

```text
学生 / 管理员 → gateway → 业务 Controller
                   └─ 身份验证 → user
reservation → UserClient   → user
            → SeatClient   → seat
            → NoticeClient → notification
user        → NoticeClient → notification
statistics  → SeatClient + BookingClient → seat + reservation
```

Gateway 采用响应式 WebClient 做鉴权。业务服务之间采用 OpenFeign。Compose 服务名是默认地址，本地启动器通过 CLIENTS_USER 等变量改为回环地址。每个有状态服务有 Controller、Service、DAO、Mapper。statistics 没有本地表，由 Feign 读取两个服务的查询模型。

## 一次预约经过哪些对象

从 `reservation/src/main/java/cn/campus/reservation/` 打开下面的类。

1. `controller/ReservationController` 接收 seatId、slot，从网关身份头提取学生 ID。
2. `service/ReservationService` 通过 UserClient 查询账号，通过 SeatClient 检查座位存在，再调用 BookingPolicy 检查校规。
3. `bo/Reservation` 用 reserve、checkIn、cancel、expire 决定合法状态转换，返回带新状态的预约对象。锁定预约记录之后再次判断状态，签到和超时任务竞争时只会有一个生效。
4. `dao/ReservationDao` 与 `mapper/BookingMapper` 保存状态。在同一事务里写入预约、时段占用和待发送消息。对“座位 + 时段”和“学生 + 时段”分别建唯一约束，冲突返回 409。
5. `service/BookingJobs` 每五秒扫描一次超时记录，每三秒投递待发送事件。释放事务删除占用，保留原预约供统计。Feign 调用失败会保留事件。扣分和通知接收方按事件编号去重。

信用规则位于 user 的 `bo/CreditPolicy`。统计口径位于 statistics 的 `bo/Usage`。座位地址采用不可变值对象 `SeatAddress`。通知是站内信，热力图结果是可交给前端着色的数据。

## 默认业务口径

- 预约入参 slot 是 **Unix 秒**，必须能被 3600 整除。按一小时一段预约，最远提前七天。允许预约当前尚未结束的时段，被释放的座位可以重新预约。
- 状态从 BOOKED 转到 CHECKED_IN、CANCELLED 或 EXPIRED。签到从时段开始生效，到截止时刻前有效。提前预约的截止时刻是开场后的签到宽限时间；当场预约有自己的宽限窗口，最晚到该时段结束。宽限时间默认 900 秒，管理员可通过 `PUT /api/admin/booking-config` 修改，修改只影响之后创建的预约。已签到的座位占用至本时段结束。下一时段有独立占用记录。
- 初始信用 100，每次超时扣 10，最低 0。信用低于 60 自动拉黑。管理员可手工拉黑或解除。黑名单限制新预约，学生仍可登录、查看通知和既有预约。
- 热力数据逐小时返回。占用秒数从签到算到时段结束或当前时刻，分母是本小时已经过的秒数。未来时段分母为零，rate 返回 0。自习室利用率为该室各座位占用秒数之和除以可用秒数之和。相同房间号按完整地址区分。违约排行按区间内 EXPIRED 次数降序，同分按用户 ID 升序。
- 座位层级保存在完整地址中。基础版按当前座位目录统计历史，适合固定布局。若要追踪开馆时间、扩容或撤座后的历史利用率，可为房间和座位增加有效期。
- 统计接口的 from 和 to 均为整点 Unix 秒，左闭右开，单次最多七天。超时扫描与远程投递有几秒延迟。

## 网关接口

除注册登录外，均需请求头 `Authorization: Bearer <token>`。以下 JSON 为请求体示例。用户名由 3～32 位字母、数字或下划线组成。密码至少 8 个字符，UTF-8 编码最多 72 字节。

| 方法与路径 | 用途 / 输入 |
| --- | --- |
| POST /api/auth/register | 注册学生，`{"username":"student01","password":"study-1234"}` |
| POST /api/auth/login | 同一请求体，返回 `{"token":"..."}`，会话有效期 24 小时 |
| GET /api/users/me | 我的角色、信用分、黑名单状态 |
| PUT /api/admin/users/{id}/blacklist?blocked=true | 管理员拉黑，false 为解除 |
| GET /api/seats | 查看五级座位目录 |
| POST /api/admin/seats | 管理员新增，`{"campus":"主校区","building":"图书馆","floorName":"2F","room":"202","label":"B01"}` |
| GET /api/admin/booking-config | 管理员查看签到宽限时间，返回 `{"graceSeconds":900}` |
| PUT /api/admin/booking-config | 管理员修改签到宽限时间，`{"graceSeconds":600}`，范围 1～3600 秒 |
| POST /api/reservations | `{"seatId":1,"slot":整点Unix秒}`，返回预约 ID、状态和签到截止时刻 |
| GET /api/reservations | 查看自己的预约 |
| POST /api/reservations/{id}/check-in | 开场后签到 |
| POST /api/reservations/{id}/cancel | 取消自己的待签到预约 |
| GET /api/notifications | 查看自己的站内信 |
| GET /api/admin/statistics?from=...&to=... | 管理员查询 heatmap、rooms、violations |

例如，已设置学生 TOKEN 后，可以在 Bash 预约下一小时。

```bash
slot=$(( ($(date +%s) / 3600 + 1) * 3600 ))
curl -sS http://127.0.0.1:8080/api/reservations \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d "{\"seatId\":1,\"slot\":$slot}"
```

## 建议你补写的逻辑

| 第一处修改 | 起点 | 验收例子 |
| --- | --- | --- |
| 自习室开放时间 | reservation 的 CampusBookingPolicy.check | 规定某校区每天 08:00～22:00 开放，21:00 的一小时允许预约，22:00 返回 403 |
| 连续违约的惩罚 | user 的 CreditPolicy.recordNoShow 和 AccountService.penalize | 给账号增加连续违约计数，重复投递同一事件只计一次 |
| 提前离座和真实占用时长 | reservation 的 Reservation、core 的 Booking、statistics 的 Usage.hour | 09:10 签到、09:40 离座，10:00 查询时占用 1800 秒、座位利用率 0.5 |

## 与 OOMall 2022 对照阅读

参考提交为 `f852bff266079c3e138d1d5ef47a73e053829d04`。校园代码按以下职责独立实现。

| OOMall 源码 | 校园项目中的落点 |
| --- | --- |
| [gateway/application.yaml](https://github.com/mingqcn/oomall-2022/blob/f852bff266079c3e138d1d5ef47a73e053829d04/gateway/src/main/resources/application.yaml) | 网关按公开路径匹配服务，StripPrefix=1 去掉 /api，例如 /api/reservations 转发为 /reservations。本地使用端口，Compose 使用服务名。 |
| [core/AuditAspect](https://github.com/mingqcn/oomall-2022/blob/f852bff266079c3e138d1d5ef47a73e053829d04/core/src/main/java/cn/edu/xmu/javaee/core/aop/AuditAspect.java) | 校园网关向 user 验证会话并覆盖身份头。core 的 CampusMvc 参数解析器为 Controller 的 @LoginUser long 参数提供登录人 ID。 |
| [core/ReturnNo](https://github.com/mingqcn/oomall-2022/blob/f852bff266079c3e138d1d5ef47a73e053829d04/core/src/main/java/cn/edu/xmu/javaee/core/model/ReturnNo.java) | core 的 exception/Reason 定义校园业务错误码。预约 BO 抛 BusinessException，ApiExceptionHandler 生成 HTTP 状态和 errno、errmsg。例：重复抢座返回 HTTP 409、errno 41005。成功响应仍是接口表中的 JSON。 |
| [goods/Product](https://github.com/mingqcn/oomall-2022/blob/f852bff266079c3e138d1d5ef47a73e053829d04/goods/src/main/java/cn/edu/xmu/oomall/goods/dao/bo/Product.java) | Product BO 封装关联查询和价格等行为。校园 Reservation 封装预约状态与时间规则，Service 编排 Feign，DAO 在事务中保存状态和占用。 |

沿着一次签到请求阅读 IdentityFilter → CampusMvc → ReservationController.checkIn → Reservation.checkIn → ReservationDao.save，可以看到身份、业务规则和事务边界分别在哪里生效。


## 分层与扩展位置

| 目录或类型 | 实际用途 |
| --- | --- |
| core/common、common/dto | 统一错误响应，以及 Feign 两端共享的账号、座位、预约摘要、通知等数据契约 |
| core/aop、core/config | LoginUser 由 MVC 参数解析器注入；AuditAction 由 Spring AOP Advisor 拦截，在管理员修改黑名单和新增座位时记录方法成功返回或抛错。日志只记录动作名与结果。 |
| core/exception、core/util | Reason、BusinessException、ApiExceptionHandler 处理业务错误；HourSlots 统一预约和统计的整点规则 |
| user/controller | AuthController 处理 CredentialsVo 并返回 LoginDto；AccountController 查询个人资料；AdminAccountController 管理黑名单；InternalAccountController 服务于 Feign |
| seat/controller | 学生查看座位目录；管理员通过 CreateSeatVo 新增座位；InternalSeatController 给预约与统计服务提供查询 |
| reservation/controller、service/dto、mapper/po | CreateReservationVo → Service → Reservation BO → DAO → ReservationPo。写操作响应使用 ReservationDto，读取预约记录时 DAO 把锁定的 PO 还原成 BO。 |
| notification/controller | InternalNoticeController 接收服务通知，NoticeController 查询当前学生的站内信，DAO 从 NoticePo 映射到通知契约 |
| statistics/service/dto | Report、SeatCell、RoomCell、Violation 等独立定义响应结构。统计只有一个管理员查询入口，数据来自两个 Feign Client。 |

OOMall 的 Common 工具类位于 core/util，core/jpa 为 JPA 仓储提供定制更新。校园工程的四个有状态服务都通过 MyBatis Mapper 明确指定更新列，统计服务直接聚合远程数据，因此本版采用 mapper/po 与 DAO 作为持久化扩展点。
