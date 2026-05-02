# Friends Plugin API 文档

## 获取 API 实例

### 方式一：通过插件实例（推荐）

```java
// 在同一插件内
FriendsPlugin plugin = ...; // 通过依赖注入或 PluginManager 获取
FriendsAPI api = plugin.getAPI();
```

### 方式二：通过 ProxyServer 静态获取

```java
import com.friends.FriendsPlugin;
import com.friends.api.FriendsAPI;

FriendsAPI api = FriendsPlugin.getAPI(server);
```

> 如果插件未加载或 API 不可用，返回 `null`。

---

## 接口方法一览

### 好友关系查询

#### `boolean areFriends(UUID uuid1, UUID uuid2)`
检查两个玩家是否为双向好友关系。
- **参数**: `uuid1` - 玩家1的UUID, `uuid2` - 玩家2的UUID
- **返回**: `true` 表示互为好友，`false` 表示不是好友或任一玩家不存在

#### `boolean isBestFriend(UUID uuid1, UUID uuid2)`
检查玩家1是否将玩家2设为特别关心（Best Friend）。
- **参数**: `uuid1` - 玩家1的UUID, `uuid2` - 玩家2的UUID
- **返回**: `true` 表示玩家2是玩家1的特别关心

#### `int getFriendCount(UUID uuid)`
获取玩家的好友总数。
- **参数**: `uuid` - 玩家UUID
- **返回**: 好友数量（整数）

#### `int getBestFriendCount(UUID uuid)`
获取玩家的特别关心好友数量。
- **参数**: `uuid` - 玩家UUID
- **返回**: 特别关心好友数量

---

### 好友列表

#### `List<FriendDocument.FriendEntry> getFriendList(UUID uuid)`
获取玩家的完整好友列表。列表已排序：特别关心优先，其次按在线状态，最后按名字字母序。
- **参数**: `uuid` - 玩家UUID
- **返回**: `List<FriendEntry>`，包含所有好友条目

#### `List<FriendDocument.FriendEntry> getBestFriendList(UUID uuid)`
获取玩家的特别关心好友列表。
- **参数**: `uuid` - 玩家UUID
- **返回**: `List<FriendEntry>`，仅包含特别关心好友

---

### 好友请求

#### `List<RequestDocument> getIncomingRequests(UUID uuid)`
获取发送给该玩家的待处理（Incoming）好友请求。
- **参数**: `uuid` - 玩家UUID
- **返回**: `List<RequestDocument>`，包含所有收到的待处理请求

#### `List<RequestDocument> getOutgoingRequests(UUID uuid)`
获取该玩家发出的待处理（Outgoing）好友请求。
- **参数**: `uuid` - 玩家UUID
- **返回**: `List<RequestDocument>`，包含所有发出的待处理请求

#### `boolean canSendRequest(UUID fromUuid, UUID toUuid)`
检查玩家1是否能向玩家2发送好友请求（考虑隐私设置）。
- **参数**: `fromUuid` - 发送者UUID, `toUuid` - 接收者UUID
- **返回**: `true` 表示可以发送，`false` 表示被隐私设置阻止

---

### 隐私设置

#### `FriendDocument.PrivacyLevel getPrivacyLevel(UUID uuid)`
获取玩家的隐私等级。
- **参数**: `uuid` - 玩家UUID
- **返回**: `PrivacyLevel` 枚举值：
  - `NONE` - 无人可发送好友请求
  - `LOW` - 仅好友的好友或特别关心可发送请求
  - `HIGH` - 所有人可发送好友请求（默认）
  - `MAX` - 所有人可发送请求并自动接受

---

### 玩家数据

#### `FriendDocument getFriendData(UUID uuid)`
获取玩家的完整好友数据文档。
- **参数**: `uuid` - 玩家UUID
- **返回**: `FriendDocument` 对象，包含好友列表和设置

#### `String getFriendNickname(UUID ownerUuid, UUID friendUuid)`
获取玩家为某好友设置的昵称（仅自己可见）。
- **参数**: `ownerUuid` - 昵称所有者UUID, `friendUuid` - 好友UUID
- **返回**: 昵称字符串，如果未设置则返回 `null`

---

### 通知与请求接收

#### `boolean isNotificationsEnabled(UUID uuid)`
检查玩家是否开启了好友上下线通知。
- **参数**: `uuid` - 玩家UUID
- **返回**: `true` 表示已开启，`false` 表示已关闭

#### `boolean isReceiveRequestsEnabled(UUID uuid)`
检查玩家是否允许接收好友请求。
- **参数**: `uuid` - 玩家UUID
- **返回**: `true` 表示可接收，`false` 表示已拒绝所有请求

---

### 在线状态

#### `boolean isPlayerOnline(UUID uuid)`
检查玩家是否在线。
- **参数**: `uuid` - 玩家UUID
- **返回**: `true` 表示在线，`false` 表示离线

#### `String getPlayerServer(UUID uuid)`
获取玩家当前所在的服务器名称。
- **参数**: `uuid` - 玩家UUID
- **返回**: 服务器名称字符串，如果玩家不在线则返回 `null`

---

## 数据模型

### FriendDocument

玩家的好友数据主文档，存储在 MongoDB `velocity_friends.friends` 集合中。

| 字段 | 类型 | 说明 |
|------|------|------|
| `uuid` | `UUID` | 玩家唯一标识（作为 `_id`） |
| `friends` | `List<FriendEntry>` | 好友条目列表 |
| `settings` | `PlayerSettings` | 玩家设置 |
| `updatedAt` | `Date` | 最后更新时间 |

### FriendDocument.FriendEntry

好友条目，表示一个好友关系。

| 字段 | 类型 | 说明 |
|------|------|------|
| `friendUuid` | `UUID` | 好友的UUID |
| `friendName` | `String` | 好友的名字（缓存） |
| `nickname` | `String` | 自己为该好友设置的昵称（仅自己可见，可为null） |
| `bestFriend` | `boolean` | 是否为特别关心 |
| `addedAt` | `Date` | 成为好友的时间 |

### FriendDocument.PlayerSettings

玩家隐私和通知设置。

| 字段 | 类型 | 说明 |
|------|------|------|
| `notifications` | `boolean` | 是否接收好友上下线通知（默认true） |
| `receiveRequests` | `boolean` | 是否接收好友请求（默认true） |
| `privacyLevel` | `PrivacyLevel` | 隐私等级（默认HIGH） |

### RequestDocument

好友请求文档，存储在 MongoDB `velocity_friends.requests` 集合中。

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | `ObjectId` | 请求唯一标识 |
| `fromUuid` | `UUID` | 发送者UUID |
| `fromName` | `String` | 发送者名字（缓存） |
| `toUuid` | `UUID` | 接收者UUID |
| `toName` | `String` | 接收者名字（缓存） |
| `sentAt` | `Date` | 发送时间 |
| `expiresAt` | `Date` | 过期时间（发送后5分钟） |
| `status` | `RequestStatus` | 请求状态 |

### RequestDocument.RequestStatus

| 枚举值 | 说明 |
|--------|------|
| `PENDING` | 待处理（可被接受/拒绝/忽略） |
| `ACCEPTED` | 已被接受，双方成为好友 |
| `DENIED` | 已被拒绝 |
| `EXPIRED` | 已过期（5分钟后自动过期） |
| `IGNORED` | 已被忽略 |

---

## 使用示例

### 示例一：检查两个玩家是否为好友

```java
FriendsAPI api = FriendsPlugin.getAPI(server);
UUID player1 = UUID.fromString("xxx-xxx-xxx");
UUID player2 = UUID.fromString("yyy-yyy-yyy");

if (api.areFriends(player1, player2)) {
    System.out.println("他们是好友！");
}
```

### 示例二：获取某玩家的所有特别关心好友并通知

```java
FriendsAPI api = FriendsPlugin.getAPI(server);
UUID targetUuid = ...;

List<FriendDocument.FriendEntry> bestFriends = api.getBestFriendList(targetUuid);
for (FriendDocument.FriendEntry entry : bestFriends) {
    if (api.isPlayerOnline(entry.getFriendUuid())) {
        Player friend = server.getPlayer(entry.getFriendUuid()).orElse(null);
        if (friend != null) {
            friend.sendMessage(Component.text("你的好友 " + targetUuid + " 上线了！"));
        }
    }
}
```

### 示例三：结合隐私设置判断能否添加好友

```java
FriendsAPI api = FriendsPlugin.getAPI(server);
UUID from = ...;
UUID to = ...;

if (api.canSendRequest(from, to)) {
    // 可以发送好友请求
} else {
    FriendDocument.PrivacyLevel level = api.getPrivacyLevel(to);
    System.out.println("对方隐私设置为: " + level);
}
```

### 示例四：获取玩家当前状态概览

```java
FriendsAPI api = FriendsPlugin.getAPI(server);
UUID playerUuid = ...;

System.out.println("好友总数: " + api.getFriendCount(playerUuid));
System.out.println("特别关心数: " + api.getBestFriendCount(playerUuid));
System.out.println("在线状态: " + (api.isPlayerOnline(playerUuid) ? "在线" : "离线"));
System.out.println("当前服务器: " + api.getPlayerServer(playerUuid));
System.out.println("通知开启: " + api.isNotificationsEnabled(playerUuid));
System.out.println("接收请求: " + api.isReceiveRequestsEnabled(playerUuid));
System.out.println("隐私等级: " + api.getPrivacyLevel(playerUuid));
```
