# tunnelmole 客户端（棋子世界首选隧道）

`棋子世界.jar` 启动时会按以下顺序找本目录下的客户端：

```
tools/tunnelmole/node_modules/tunnelmole/dist/bin/tunnelmole.js
```

找到且本机装有 Node.js（`node` 在 PATH 或默认安装目录）时，优先用 tunnelmole 建立公网隧道；
找不到则自动跳过，继续尝试 cloudflared → pinggy → localhost.run。

## 安装

仓库不收录 `node_modules`。克隆后在本目录执行一次：

```bash
npm install
# 国内网络可加镜像：
npm install --registry=https://registry.npmmirror.com
```

## 手动试用

```bash
node node_modules/tunnelmole/dist/bin/tunnelmole.js 8080
```

免费隧道地址不固定，重启或断线后会变化。
