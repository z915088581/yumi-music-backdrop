# YUMI MUSIC API

三端共用的音源网关协议。服务端无第三方依赖，`node server/index.js` 即启动，默认端口 `36512`（可用 `PORT` 环境变量覆盖）。

所有响应统一为：

```json
{ "code": 0, "data": { } }
```

出错时：

```json
{ "code": 404, "message": "酷狗官方未返回可用地址（可能为付费曲目）" }
```

`code` 与 HTTP 状态码一致。所有接口允许跨域（`Access-Control-Allow-Origin: *`）。

## 数据结构

### Song

```json
{
  "source": "kuwo",
  "id": "51685512",
  "name": "晴天",
  "artist": "周杰伦",
  "album": "叶惠美",
  "duration": 269,
  "cover": "https://...",
  "payload": { "rid": "51685512" }
}
```

- `source`：`netease` / `kugou` / `kuwo` / `qq` / `soda`
- `id`：各平台自己的 ID（网易数字 ID、酷我 rid、酷狗 hash、QQ songmid、汽水 track_id）
- `duration`：秒
- `payload`：平台附加字段，客户端可忽略

## 接口

### `GET /api/health`

```json
{ "code": 0, "data": { "ok": true, "version": "1.0.0", "sources": 5 } }
```

### `GET /api/sources`

返回五个音源及能力：

```json
{
  "code": 0,
  "data": [
    { "id": "netease", "name": "网易云音乐", "search": true, "note": "" },
    { "id": "soda", "name": "汽水音乐", "search": false, "note": "搜索需自填接口，可用分享链接解析" }
  ]
}
```

### `GET /api/search`

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `keyword` | 是 | 关键词 |
| `source` | 否 | `all`（默认）或五源之一 |
| `page` | 否 | 默认 1 |
| `limit` | 否 | 默认 24，最大 40 |

`source=all` 时服务端轮询交错各源结果并去重，避免单一平台刷屏。

```json
{ "code": 0, "data": { "songs": [Song], "source": "all", "keyword": "晴天" } }
```

### `GET /api/play`

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| `source` | 是 | 音源 ID |
| `id` | 是 | 平台曲目 ID |
| `quality` | 否 | `exhigh` / `high` / `medium` / `low` |
| `name` / `artist` | 否 | 用于 VIP/付费曲跨源回退匹配 |
| `fallback` | 否 | 默认 `1`；传 `0` 关闭跨源回退 |

```json
{
  "code": 0,
  "data": {
    "url": "https://...mp3",
    "type": "mp3",
    "quality": "320k",
    "fallback": true,
    "source": "kuwo",
    "originalSource": "netease",
    "matched": { "name": "晴天", "artist": "周杰伦" }
  }
}
```

**跨源回退**只使用另外四个平台的官方搜索/播放接口，不会调用任何解灰服务。找不到时返回 404。

### `GET /api/lyric`

| 参数 | 必填 |
| --- | --- |
| `source` | 是 |
| `id` | 是 |

```json
{ "code": 0, "data": { "lrc": "[00:00.000]...", "tlyric": "" } }
```

### `GET /api/match`

按歌名 + 歌手在四源中匹配并直接取流，用于客户端只有元数据、没有平台 ID 的场景。

参数：`name`、`artist`、`quality`、`fallback`。响应同 `/api/play`。

### `GET /api/soda/resolve`

解析汽水音乐分享链接或纯 track_id：

| 参数 | 必填 |
| --- | --- |
| `link` | 是（链接或 10 位以上数字 ID） |

```json
{ "code": 0, "data": { "trackId": "7304719759323564095" } }
```

取元数据请接着调用 `/api/soda/track?id=...`。

### `GET /api/soda/track`

| 参数 | 必填 |
| --- | --- |
| `id` 或 `link` | 二选一 |

返回汽水曲目元数据（`Song`），不含播放地址。播放仍走 `/api/play?source=soda&id=...`，返回的是官方试听流。

## 自填接口约定

App / Web / Windows 的「自填接口」只需要实现上面四个端点：

- `GET /api/search?keyword=...&source=all&limit=...`
- `GET /api/play?source=...&id=...&name=...&artist=...`
- `GET /api/lyric?source=...&id=...`
- `GET /api/soda/resolve?link=...`（可选，用于汽水链接解析）

最小返回结构：

```json
// search
{ "code": 0, "data": { "songs": [ { "source": "netease", "id": "123", "name": "歌名", "artist": "歌手", "duration": 240, "cover": "" } ] } }

// play
{ "code": 0, "data": { "url": "https://...", "type": "mp3" } }

// lyric
{ "code": 0, "data": { "lrc": "[00:00.000]歌词" } }
```

客户端不依赖 `payload`，也不依赖平台特有字段；只要 `source + id + name + artist + duration` 足够即可播放。

## 缓存

服务端对搜索、取流、歌词做 60–180 秒内存缓存，减少对平台的重复请求。重启即清空。
