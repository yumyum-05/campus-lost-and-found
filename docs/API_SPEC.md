# 拾光 · 校园失物招领平台 RESTful API 契约文档

> 基础路径：`/api`  
> 认证方式：`Authorization: Bearer <JWT_TOKEN>`  
> 统一响应体格式：
> ```json
> {
>   "code": 200,
>   "message": "ok",
>   "data": {}
> }
> ```
> 错误码规范：`200` 成功、`400` 参数校验失败、`401` 未登录/Token过期、`403` 无权限、`409` 业务冲突（如乐观锁抢领冲突）、`500` 服务器异常。

---

## 一、成员 A 接口范围（用户安全 + 线索评论 + 实时通知）

### 1.1 认证与用户 (`/api/auth`, `/api/users`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | 学号注册（校验学号唯一、BCrypt加密） | 公开 |
| `POST` | `/api/auth/login` | 学号 + 密码登录，返回 JWT Token 与用户信息 | 公开 |
| `GET` | `/api/users/me` | 获取当前登录用户资料、信用分与勋章等级 | 登录 |
| `PUT` | `/api/users/me` | 更新个人联系方式（手机/微信/学院/头像） | 登录 |

### 1.2 线索评论 (`/api/comments`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/comments/item/{itemId}` | 获取某帖子的树形二级评论列表 | 公开 |
| `POST` | `/api/comments` | 发表评论/回复（触发 DFA 敏感词过滤 + 通知帖主） | 登录 |
| `DELETE` | `/api/comments/{id}` | 删除自己的评论（或管理员删除） | 登录 |

### 1.3 站内通知 (`/api/notifications`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/notifications` | 获取当前用户消息列表 + 未读数 | 登录 |
| `PUT` | `/api/notifications/{id}/read` | 标记单条已读 | 登录 |
| `PUT` | `/api/notifications/read-all` | 全部标记已读 | 登录 |
| `WS/SSE` | `/ws/notify` | 实时消息推送通道（匹配命中/认领进度/新评论） | 登录 |

---

## 二、成员 B 接口范围（失物广场 + 校园地图 + 防冒领核验 + 上传）

### 2.1 失物/招领广场 (`/api/items`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/items` | 分页多维检索（`type`, `category`, `campusZone`, `status`, `keyword`, `page`, `size`） | 公开 |
| `GET` | `/api/items/{id}` | 获取物品详情（**严禁返回 `verifyAnswer` 明文**） | 公开 |
| `POST` | `/api/items` | 发布寻物/招领（发布后发出 `ItemPublishedEvent` 触发成员 C 异步撮合） | 登录 |
| `PUT` | `/api/items/{id}` | 编辑自己发布的帖子 | 登录 |
| `PATCH` | `/api/items/{id}/resolve` | 标记为「已找回」 | 登录 |
| `GET` | `/api/items/map-stats` | 获取各校园建筑未找回数量（供 SVG 校园地图渲染） | 公开 |

### 2.2 防冒领认领核验 (`/api/claims`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/claims` | 失主提交核验答案发起认领申请 | 登录 |
| `GET` | `/api/claims/mine` | 我提交的认领申请进度列表 | 登录 |
| `GET` | `/api/claims/received/{itemId}` | 拾主查看某帖子收到的全部认领申请 | 登录(帖主) |
| `POST` | `/api/claims/{claimId}/review` | 拾主审核通过/驳回（`@Transactional` + 乐观锁更新主表状态、解锁联系方式、触发信用分） | 登录(帖主) |

### 2.3 图片上传 (`/api/files`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/files/upload` | 上传图片（校验格式 jpg/png/webp 与大小 <= 5MB），返回可访问 URL | 登录 |

---

## 三、成员 C 接口范围（智能撮合 + 管理审核 + ECharts 看板）

### 3.1 智能寻物-招领匹配 (`/api/matches`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/matches/mine` | 获取与当前用户帖子相关的高分智能匹配列表 | 登录 |
| `POST` | `/api/matches/scan` | 手动触发一次全量/增量匹配扫描 | 登录 |
| `PATCH` | `/api/matches/{id}/dismiss` | 忽略某条匹配建议 | 登录 |

### 3.2 管理员审核台 (`/api/admin`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/admin/audits` | 分页获取待审核队列（敏感证件 / 高价值 / 用户举报） | ADMIN |
| `POST` | `/api/admin/audits/{id}/handle` | 审核通过上架或驳回下架（同步更新主表 `audit_status` 并通知发帖人） | ADMIN |
| `POST` | `/api/admin/reports` | 学生端举报违规帖子 | 登录 |
| `PATCH` | `/api/admin/users/{userId}/status` | 封禁/解封违规账号 | ADMIN |

### 3.3 数据统计与报表导出 (`/api/stats`)
| 方法 | 路径 | 说明 | 权限 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/stats/overview` | 累计找回率、平均找回耗时、本周新增、高频丢失区域 TOP 5 | 公开/ADMIN |
| `GET` | `/api/stats/trend` | 近 7 天 / 30 天发布量与找回量趋势（供 ECharts 折线图） | ADMIN |
| `GET` | `/api/stats/export` | EasyExcel 导出本月校园失物招领汇总报表 `.xlsx` | ADMIN |
