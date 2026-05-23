# 鱼缸水质监控系统

> 一个用于家庭大鱼缸的水质监控 & 远程控制全栈演示系统。

## 架构一览

```
┌─────────────────────┐     Redis (List)      ┌─────────────────────┐
│  collector-service  │ ────── aq:sensor:queue ─▶  biz-service        │
│  (端口 8081)        │   定时采集 -> rightPush │   (端口 8082)        │
│  - 模拟 pH/氨氮/水温│                         │   - 消费并判断阈值    │
└─────────────────────┘                         │   - 报警落 MySQL     │
                                                │   - SSE 实时推送      │
          ▲                                     └──────────┬──────────┘
          │                                                │ REST / SSE
          │                                                ▼
          │                                    ┌─────────────────────┐
          │                                    │  React 大屏 (5173)   │
          │                                    │  - 三条实时曲线        │
          │                                    │  - 报警滚动记录        │
          │                                    │  - 排水/加水/停止按钮  │
          │                                    └─────────────────────┘
          │
   ┌──────┴───────┐
   │   common     │  SensorData / QueueConstants 等共享定义
   └──────────────┘
```

## 模块说明

- `common/`：共享模块，统一维护 `SensorData` DTO、`QueueConstants` 常量等，确保两个微服务之间序列化格式完全一致。
- `collector-service/`：数据采集微服务，`SensorSimulator` 随机模拟三路传感器，`SensorCollectScheduler` 每隔 3 秒通过 `StringRedisTemplate` 向 Redis List 的 `aq:sensor:queue` 右推入队。
- `biz-service/`：核心业务微服务，`SensorDataConsumer` 每 500ms 批量从队列 `leftPop` 消费（最多 100 条/轮），`AlarmService` 依据 `ThresholdConfig` 判定是否越界，命中后写入 `t_alarm`；同时通过 `RealtimePushService` 向所有 SSE 订阅者广播。内置 HikariCP 连接池监控（`PoolMonitor`）与 Actuator 健康检查。
- `web/`：Vite + React 前端，借助 `echarts-for-react` 展示实时曲线，`EventSource` 长连接接收后端推送。
- `sql/init.sql`：MySQL 建库建表脚本。
- `docker-compose.yml`：一键拉起 Redis + MySQL。

## 序列化一致性保障

两个微服务通过 `common` 模块共享同一个 `SensorData` 类：

```java
// common/src/main/java/com/aquarium/common/dto/SensorData.java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)  // 容错：未知字段不报错
public class SensorData implements Serializable {
    private String sensorId;
    private String sensorName;
    private String unit;
    private double value;
    private long timestamp;
}
```

队列 key 也通过 `QueueConstants.SENSOR_QUEUE_KEY` 统一维护，避免两端拼写不一致。

## 连接池防耗尽配置（HikariCP）

`biz-service/src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    hikari:
      pool-name: AquariumHikariPool
      maximum-pool-size: 20       # 默认 10 太小，高并发下容易耗尽
      minimum-idle: 5              # 保持 5 个空闲连接
      connection-timeout: 30000    # 获取连接超时 30s（防止接口永久阻塞）
      idle-timeout: 600000         # 空闲连接 10min 后回收
      max-lifetime: 1800000        # 连接最大存活 30min（必须 < MySQL wait_timeout）
      leak-detection-threshold: 60000  # 连接持有超过 60s 打印警告栈（泄漏检测）
      validation-timeout: 5000     # 连接校验超时
  jpa:
    open-in-view: false            # 避免 OSIV 导致连接被长时间持有
```

每 30s 自动输出连接池状态到日志（`PoolMonitor`），可通过 Actuator 查看详情：

```bash
curl http://localhost:8082/actuator/health
curl http://localhost:8082/actuator/metrics/hikaricp.connections.active
```

## 快速启动

### 1. 启动中间件

```bash
docker compose up -d
# 启动后：Redis 6379，MySQL 3306 (root/root) ，库名 aquarium
```

### 2. 构建 & 启动（先编译 common）

```bash
# 在项目根目录
./mvnw install -pl common -DskipTests
./mvnw install -DskipTests
```

### 3. 启动采集微服务

```bash
cd collector-service
./mvnw spring-boot:run
```

端口：`8081`。开放测试接口：

```bash
curl http://localhost:8081/api/sensors/sample
# 注入异常（比如把 pH 设为 9.5 触发报警）
curl -X POST "http://localhost:8081/api/sensors/ph/anomaly?value=9.5"
# 清除异常
curl -X DELETE http://localhost:8081/api/sensors/ph/anomaly
```

### 4. 启动核心业务微服务

```bash
cd biz-service
# 默认使用 H2 内存库（无需 MySQL 即可跑通）
./mvnw spring-boot:run
# 如需使用 MySQL：
SPRING_PROFILES_ACTIVE=mysql MYSQL_HOST=127.0.0.1 MYSQL_PASSWORD=root \
  ./mvnw spring-boot:run
```

端口：`8082`。开放接口：

| 方法 | 路径 | 说明 |
| ---- | ---- | ---- |
| GET | `/api/latest` | 各传感器最新值 |
| GET | `/api/history` | 最近 60 点历史 |
| GET | `/api/alarms` | 最近 50 条报警 |
| GET | `/api/control-logs` | 最近 20 条控制日志 |
| POST | `/api/control/drain` | 模拟开始排水 |
| POST | `/api/control/fill` | 模拟开始加水 |
| POST | `/api/control/stop` | 模拟停止操作 |
| GET | `/api/stream/sensor` | SSE 长连接，事件名 `sensor` / `control` |
| GET | `/actuator/health` | 健康检查（含连接池状态） |
| GET | `/actuator/metrics` | 各项指标 |

### 5. 启动前端

```bash
cd web
npm install
npm run dev
```

浏览器访问 <http://localhost:5173>，Vite 已配置把 `/api` 代理到 `http://127.0.0.1:8082`。

## 阈值配置

在 `biz-service/src/main/resources/application.yml`：

```yaml
aquarium:
  thresholds:
    ph-min: 6.5
    ph-max: 8.5
    nh3n-max: 0.5
    temp-min: 22.0
    temp-max: 30.0
```

## 关键代码速览

- 共享 DTO：[SensorData](common/src/main/java/com/aquarium/common/dto/SensorData.java)
- 队列常量：[QueueConstants](common/src/main/java/com/aquarium/common/constant/QueueConstants.java)
- 报警实体：[Alarm](biz-service/src/main/java/com/aquarium/biz/entity/Alarm.java)
- 阈值判断：[AlarmService](biz-service/src/main/java/com/aquarium/biz/service/AlarmService.java)
- Redis 消费（批量 + 限流）：[SensorDataConsumer](biz-service/src/main/java/com/aquarium/biz/service/SensorDataConsumer.java)
- 连接池监控：[PoolMonitor](biz-service/src/main/java/com/aquarium/biz/config/PoolMonitor.java)
- SSE 推送：[RealtimePushService](biz-service/src/main/java/com/aquarium/biz/service/RealtimePushService.java)
- 控制接口：[ControlController](biz-service/src/main/java/com/aquarium/biz/controller/ControlController.java)
- 前端大屏：[App.jsx](web/src/App.jsx)
