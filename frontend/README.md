# 前端（剩余汇总 + 管理员页版）

在上一版（离座版）基础上新增，学生端原有功能不变：

- 两页学生端右侧新增「剩余空闲（当前时段）」：全校剩余 / 图书馆 / 教学楼，随所选时段的 occupancy 实时变。口径：房间启用、非维修、且不在当前时段占用列表里。教室级剩余在下方房间列表里（每间房的「空闲 N」）。
- 新增 `admin.html` 管理员页，学生端顶栏有「管理员 →」入口：
  - 黑名单管理：用户列表（信用分/连续违约/状态），拉黑/解封（`PUT /api/admin/users/{id}/blacklist?blocked=`）
  - 座位维修维护：按编号搜索座位，开关维修并填原因（`PUT /api/admin/seats/{id}/maintenance`）
  - 使用率统计：按日期范围查各教室平均利用率、违约排行、座位占用热力 Top 20（`GET /api/admin/statistics?from=&to=`）
  - 与学生端共用 localStorage 的 `campus_token`；非管理员账号会被提示换号。

## 用法
后端起来后在 frontend 目录 `python -m http.server 5500`，打开
`localhost:5500/seatlayer_library_web.html` 或 `localhost:5500/admin.html`。
网关地址在每个文件顶部的 `API_BASE` 常量（默认 http://localhost:8080）。

## 验证边界
三页 JS 均过 `node --check`；admin.html 用 mock 后端（按真实接口契约）跑过登录态、用户列表、座位搜索、统计渲染；剩余汇总函数用构造数据验过口径。**没有连过真实后端**，第一次测时如有报错把浏览器控制台和后端日志发我。

## 仍未达到的需求（报告里写不足）
教室增删改、座位增删、房间启用停用没有后端接口；超时自动释放没有管理员配置接口（宽限时间是环境变量）。这两项要补得动后端，不在前端这一包里。
