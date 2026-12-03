# 工作留痕（Work Log）

**记录时间**：2026-12-01  
**项目**：`hm-dianping`（黑马点评）  
**本次变更范围**：
1. 新建现代化前端工程与容器化部署方案：`./frontend/`
2. 修复后端登录鉴权与拦截器阻塞 Bug：`UserServiceImpl.java`、`RefreshTokenInterceptor.java`

---

## 一、后端 Bug 修复留痕

### 1. [UserServiceImpl.java](file:///Users/edisonchan/Downloads/hm-dianping/src/main/java/com/hmdp/service/impl/UserServiceImpl.java)

| 序号 | 位置 | 原问题现象与根因 | 修复方案 |
| :--- | :--- | :--- | :--- |
| 1 | `sendCode` | `if (!RegexUtils.isPhoneInvalid(phone))` 逻辑取反，导致合法 11 位手机号（如 `13686869696`）直接报 `InvalidPhoneNumber` | 改为 `if (RegexUtils.isPhoneInvalid(phone))` 返回 `"手机号格式错误！"`，并将验证码日志改为 `log.info` 便于联调查看 |
| 2 | `login` | 同上，手机号校验 `if (!RegexUtils.isPhoneInvalid(phone))` 逻辑取反 | 改为 `if (RegexUtils.isPhoneInvalid(phone))` 返回 `"手机号格式错误！"` |
| 3 | `login` | `BeanUtil.beanToMap(userDTO)` 直接写入 `StringRedisTemplate`，其中 `id` 为 `Long` 类型会抛 `ClassCastException`，`icon` 为 `null` 时存在空指针风险 | 使用 `CopyOptions.create().setIgnoreNullValue(true).setFieldValueEditor(...)` 将所有非空字段值统一转为 `String` |
| 4 | `login` | Redis 缓存 Key 误写为 `LOGIN_USER_KEY + phone`，而拦截器按 `LOGIN_USER_KEY + token` 读取，导致登录后仍无法通过鉴权 | 修正为 `LOGIN_USER_KEY + token`，并在登录成功后删除已消费的验证码 Key |
| 5 | `createUserWithPhone` | 新手机号自动注册保存后末尾误写 `return null;`，导致首次登录拷贝 `UserDTO` 报 `NullPointerException` | 修正为 `return user;` |

### 2. [RefreshTokenInterceptor.java](file:///Users/edisonchan/Downloads/hm-dianping/src/main/java/com/hmdp/utils/RefreshTokenInterceptor.java)

| 序号 | 位置 | 原问题现象与根因 | 修复方案 |
| :--- | :--- | :--- | :--- |
| 1 | `preHandle` | 拦截器（`order = 0`）在 `token` 为空或失效时虽然 `return true` 放行，但提前执行了 `response.setStatus(401)`，污染了 `/shop/**`、`/user/code`、`/user/login` 等白名单接口的 HTTP 状态码 | 移除提前设置 `401` 的代码，真正的未登录 `401` 拦截统一由 `LoginInterceptor`（`order = 1`）负责 |
| 2 | `preHandle` | 刷新 Token 有效期误用了 `RedisConstants.LOGIN_CODE_TTL`（2 分钟），导致活跃用户登录态 2 分钟即失效 | 修正为 `RedisConstants.LOGIN_USER_TTL` |

---

## 二、前端重构与容器化交付（`./frontend/`）

- **技术栈**：Vue 3 + Vite 5 + Vue Router 4 + Axios + Element Plus（移动端 440px H5 卡片风格，PC 端居中展示）。
- **核心链路实现**：
  - [request.js](file:///Users/edisonchan/Downloads/hm-dianping/frontend/src/utils/request.js)：统一 `baseURL: '/api'`，请求头自动注入 `authorization`，内置字符级 16 位以上长整数转字符串解析器（防止 64 位 `Long` 订单号丢失精度）。
  - [ShopDetailView.vue](file:///Users/edisonchan/Downloads/hm-dianping/frontend/src/views/ShopDetailView.vue) + [OrderPayDialog.vue](file:///Users/edisonchan/Downloads/hm-dianping/frontend/src/components/OrderPayDialog.vue)：实现 **秒杀防连点 → 拿到 `orderId` 后以 `500ms` 间隔最多轮询 `15` 次 `GET /api/voucher-order/{id}` 确认 Kafka 落库 → 展示 15 分钟支付倒计时与“立即支付”（`POST /api/voucher-order/pay/{id}`）** 完整闭环，超时提供手动刷新，关闭弹窗/离开页面自动清理所有定时器。
  - **Nginx 与 Docker**：[Dockerfile](file:///Users/edisonchan/Downloads/hm-dianping/frontend/Dockerfile)（多阶段构建）、[nginx.conf](file:///Users/edisonchan/Downloads/hm-dianping/frontend/nginx.conf)（History 路由兜底 + `/api/` 反代至宿主机 `8081`）、[docker-compose.yml](file:///Users/edisonchan/Downloads/hm-dianping/frontend/docker-compose.yml)。

---

## 三、验证记录

1. 前端构建：`cd frontend && npm run build` 零报错通过。
2. 后端编译：`mvn test-compile` 验证 Java 代码编译通过。
3. 联调提示：修改后端 Java 代码后，需重启 `HmDianPingApplication`（`8081` 端口）使修复生效，随后即可在 `http://127.0.0.1:5173/login` 使用数据库已有手机号（如 `13686869696`）发送验证码并登录。
