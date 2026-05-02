# Friends

A Hypixel-style friends system plugin for Velocity Minecraft proxy.

## Features

- **Full friend management** — Add, remove, accept, deny friend requests
- **Best Friends** — Mark prioritized friends with special treatment
- **Nicknames** — Set personal nicknames for friends (visible only to you)
- **Privacy settings** — Control who can send you friend requests (`none`, `low`, `high`, `max`)
- **Notifications** — Toggle online/offline and server-switch alerts
- **Auto-expiry** — Friend requests expire after 5 minutes
- **MongoDB storage** — Persistent data with thread-safe operations
- **Public API** — Integrate with other plugins via `FriendsAPI`

## Commands

| Command | Alias | Description |
|---------|-------|-------------|
| `/friend help` | `/f help` | Show help menu |
| `/friend add <player>` | `/f add` | Send a friend request |
| `/friend accept <player>` | `/f accept` | Accept a request |
| `/friend deny <player>` | `/f deny` | Deny a request |
| `/friend remove <player>` | `/f remove` | Remove a friend |
| `/friend removeall` | `/f removeall` | Remove all non-best friends |
| `/friend list [page|best]` | `/f list` | View friend list |
| `/friend requests [page]` | `/f requests` | View pending requests |
| `/friend best <player>` | `/f best` | Toggle Best Friend status |
| `/friend nickname <player> [nick]` | `/f nickname` | Set a nickname |
| `/friend notifications` | `/f notifications` | Toggle notifications |
| `/friend toggle` | `/f toggle` | Toggle request receiving |
| `/privacy [none|low|high|max]` | | Manage privacy settings |

## Permissions

| Permission | Description |
|------------|-------------|
| `friends.command` | Base permission for all friend commands |
| `friends.command.add/accept/deny/remove/removeall/list/requests/best/nickname/notifications/toggle` | Individual sub-command permissions |
| `friends.command.privacy` | Access to `/privacy` command |
| `friends.bypass.privacy` | Bypass privacy settings |
| `friends.bypass.limit` | Bypass friend count limits |

## API

```java
FriendsAPI api = FriendsPlugin.getAPI(server);

// Query
boolean areFriends = api.areFriends(uuid1, uuid2);
List<FriendDocument.FriendEntry> friends = api.getFriendList(uuid);
int online = api.getFriendCount(uuid);

// Status
boolean online = api.isPlayerOnline(uuid);
String server = api.getPlayerServer(uuid);
```

## Configuration

All messages, limits, and MongoDB connection settings are in `config.conf`.

```hocon
mongodb {
    uri = "mongodb://localhost:27017"
    database = "velocity_friends"
}
```

## Build

```bash
./gradlew build
```

Output JAR will be in `build/libs/`.
