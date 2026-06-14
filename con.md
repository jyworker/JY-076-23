# 解决 SubscriptionOperation.cancel 重复撤订问题

> **Workspace:** /home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23

---

**User**

解决 SubscriptionOperation.cancel 在网络抖动下重复撤订的问题，要求引入幂等防重机制、并发锁、重试窗口约束与回调对账补偿，确保多次请求只产生一次业务生效结果。

**Assistant**

我来帮你解决这个问题。首先让我了解一下项目结构和相关代码。

让我继续探索更多关键文件：


让我继续阅读更多关键文件：




现在我已经理解了项目结构。让我设计并实现完整的防护机制。我将创建以下组件：

1. **幂等存储** - 记录已成功的撤订操作
2. **并发锁管理器** - 防止同一订阅并发撤订
3. **重试窗口管理器** - 控制重试频率
4. **对账补偿器** - 状态不确定时查询确认
5. **安全撤订请求类** - 携带幂等键
6. **修改 SubscriptionOperation** - 集成所有机制

首先创建幂等存储和核心防护类：


让我查看 SubscriptionData 的结构以确保对账补偿器的正确性：


现在创建安全撤订请求类，然后集成所有机制：




现在创建安全撤订的门面类，然后修改 SubscriptionOperation：






现在修改 SubscriptionOperation.java，集成所有机制并提供安全撤订方法：






让我查看完整的 SubscriptionOperation 文件并补充 setter 方法：








现在更新 CancelReconciliationCompensator，使用直接的 setter 而不是反射：










现在验证实现，先编译项目：





编译成功！现在运行单元测试：






编译有访问权限问题，需要修复。让 SafeSubscriptionCancelExecutor 继承 IyzipayResource：








所有测试通过！让我再运行诊断检查确保没有问题：






已成功完成 `SubscriptionOperation.cancel` 的网络抖动防护方案。以下是实现的完整说明：

## 实现总览

针对网络抖动下的重复撤订问题，实现了**四层防护机制**，确保多次请求只产生一次业务生效结果。

---

## 新增文件

### 1. 幂等防重存储 - [IdempotencyStore.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23/src/main/java/com/iyzipay/model/subscription/IdempotencyStore.java)
- 基于 `ConcurrentHashMap` 的线程安全幂等键存储
- 支持 TTL（默认24小时）自动过期清理
- 同一幂等键的请求直接返回缓存的成功结果

### 2. 并发锁管理器 - [SubscriptionCancelLockManager.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23/src/main/java/com/iyzipay/model/subscription/SubscriptionCancelLockManager.java)
- 按 `subscriptionReferenceCode` 粒度的 `ReentrantLock` 本地锁
- 带引用计数的锁 holder，自动清理无引用的锁
- 支持可超时的 `tryLock`（默认30秒），防止死锁

### 3. 重试窗口管理器 - [RetryWindowManager.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23/src/main/java/com/iyzipay/model/subscription/RetryWindowManager.java)
- 滑动时间窗口控制（默认60秒窗口内最多3次尝试）
- 最小重试间隔约束（默认1秒），防止瞬时风暴
- 可查询下次允许请求的时间戳

### 4. 对账补偿器 - [CancelReconciliationCompensator.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23/src/main/java/com/iyzipay/model/subscription/CancelReconciliationCompensator.java)
- 当 HTTP 调用异常时触发补偿查询
- 调用 `Subscription.retrieve()` 查询真实状态
- 若已为 CANCELED/UNPAID/EXPIRED 等终态，构造等效成功结果返回
- 支持多次重试查询（默认3次，间隔2秒）

### 5. 安全撤订请求 - [CancelSubscriptionRequest.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23/src/main/java/com/iyzipay/request/subscription/CancelSubscriptionRequest.java)
- 继承 `Request`，自动生成 UUID 幂等键
- 可配置：锁超时、窗口大小、最大重试次数、最小间隔、是否启用对账

### 6. 安全撤订执行器 - [SafeSubscriptionCancelExecutor.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23/src/main/java/com/iyzipay/model/subscription/SafeSubscriptionCancelExecutor.java)
- 编排四层防护的核心执行流程：
  1. **幂等检查** → 命中直接返回缓存
  2. **窗口限流** → 超限返回 `RETRY_WINDOW_EXCEEDED`
  3. **并发锁获取** → 超时返回 `CONCURRENT_LOCK_TIMEOUT`
  4. **双重幂等检查**（获取锁后再次校验）
  5. **执行撤订 HTTP 请求**
  6. **成功则写入幂等缓存 + 重置窗口计数**
  7. **异常则触发对账补偿**（若启用）

---

## 修改文件

### [SubscriptionOperation.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-076/JY-076-23/src/main/java/com/iyzipay/model/subscription/SubscriptionOperation.java)
- 新增 `setSubscriptionUpgradeData()` 方法
- 新增两个静态入口方法：
  - `cancelSafely(String subscriptionReferenceCode, Options options)` — 快速使用
  - `cancelSafely(CancelSubscriptionRequest request, Options options)` — 精细配置

---

## 使用方式

**方式一**：最简调用（使用默认配置）
```java
SubscriptionOperation result = SubscriptionOperation.cancelSafely("sub-123", options);
```

**方式二**：精细化配置
```java
CancelSubscriptionRequest request = new CancelSubscriptionRequest("sub-123");
request.setIdempotencyKey("my-biz-key-20240614-001");  // 业务自定义幂等键
request.setMaxRetryAttempts(5);                        // 窗口内最大5次
request.setRetryWindowMillis(120_000);                  // 2分钟窗口
request.setEnableReconciliation(true);                  // 启用对账补偿

SubscriptionOperation result = SubscriptionOperation.cancelSafely(request, options);
```

**向后兼容**：原 `cancel()` 方法完全保留，不受影响。

---

## 验证结果
- ✅ Maven 编译通过
- ✅ 全部9个现有单元测试通过
- ✅ IDE 诊断无错误

---

