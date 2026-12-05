# 2 核 2G 服务器上线说明

此发布包运行前端、Spring Boot、单进程 FastAPI、MySQL、单节点 Elasticsearch 和持久化的 Milvus Lite。图片保存到本地 Docker 卷，不部署 MinIO、etcd 或 Milvus Standalone。Milvus Lite 只适合低并发、小规模知识库；它不开放端口，也只能由一个 AI 服务进程持有。扩容或需要高可用时，将 `MILVUS_URI` 改为独立 Milvus/Zilliz 服务地址。

2C2G 专用 Compose 的容器内存上限合计约 1,352MB（MySQL 320、FastAPI/Lite 256、ES 360、Java 384、前端 32），特意为内核、Docker、页缓存与短时峰值留下约 650MB。上限不是实际内存，也不是通过验收的证据；ES 和 Java 的堆外内存可能先触顶，必须实测。

## 上传和初始化

1. 本地根目录执行 `powershell -ExecutionPolicy Bypass -File deploy/package-release.ps1`，上传生成的 `guangji-release.tar.gz`；不要上传工作目录本身，其中包含约 2.8GB 的本地数据库、备份、日志、缓存和开发依赖。
2. 在服务器解压至固定目录，例如 `mkdir -p /opt/guangji && tar -xzf guangji-release.tar.gz -C /opt/guangji`。在该目录执行 `cp deploy/.env.production.example .env`，填入所有真实密码、`AI_INTERNAL_TOKEN`、`QWEN_API_KEY`、生产 SMTP 配置，以及 `DEMO_UNLIMITED_PASSWORD`，然后运行 `chmod 600 .env`。
3. 确保已安装 Docker Engine 和 Docker Compose v2。数据盘应有足够空间用于 MySQL、上传文件、Elasticsearch 和 Milvus Lite 数据。
4. Swap 只能避免瞬时退出，不能作为 2GB 内存扩容替代；必须按下方验收记录实际 RSS 和峰值。

## 启动与验收

```bash
cd /opt/guangji
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml config --quiet
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml up -d --build
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml ps
curl -fsS http://127.0.0.1:8080/api/v1/status
docker stats --no-stream
```

对外只开放反向代理的 HTTPS 端口。当前容器将站点监听在 `${HTTP_PORT:-8080}`；MySQL、Elasticsearch 和向量库均不应映射到公网。上线后保留 `docker compose ... logs` 和 `docker stats --no-stream` 的首日记录；若内存持续接近上限，先迁移向量库和对象存储，再增加服务器规格。

首次启动会同时初始化 `.env` 中的首位管理员 `guangji-admin`，以及普通用户 `guangji-demo`。管理员拥有后台权限但不自动获得无限 AI 额度；`guangji-demo` 仅拥有无限 AI 额度，角色始终是 `USER`，不影响其他用户注册及其正常额度。确认两者都能登录后，立即清空 `.env` 中的 `ADMIN_BOOTSTRAP_*` 和 `DEMO_UNLIMITED_PASSWORD`，再用同一条 2C2G Compose 命令更新。

## 备份与恢复

在 `/opt/guangji` 执行，先创建 `backup/` 目录并把 `.env` 单独备份（`chmod 600`）。卷名前缀通常是 Compose 项目目录名，可用 `docker volume ls` 确认后替换下面命令中的 `<项目>_`。

```bash
# 1. MySQL：暂停知识索引队列（后台“知识库 → 索引队列 → 暂停”），保证条目与索引一致
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml exec -T mysql \
  sh -c 'exec mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --routines --databases "$MYSQL_DATABASE"' \
  > backup/mysql-$(date +%F).sql

# 2. 文件、APK、Milvus Lite 与 ES 数据卷
docker run --rm -v <项目>_uploads:/data -v "$PWD/backup":/backup alpine tar czf /backup/uploads.tgz -C /data .
docker run --rm -v <项目>_apk:/data -v "$PWD/backup":/backup alpine tar czf /backup/apk.tgz -C /data .
docker run --rm -v <项目>_milvus_lite_data:/data -v "$PWD/backup":/backup alpine tar czf /backup/milvus-lite.tgz -C /data .
docker run --rm -v <项目>_es_data:/data -v "$PWD/backup":/backup alpine tar czf /backup/es.tgz -C /data .
```

恢复步骤（会覆盖现有数据，先停服并再次确认备份文件完整）：

```bash
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml down
# 还原 MySQL（容器启动后导入）
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml up -d mysql
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml exec -T mysql \
  sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' < backup/mysql-YYYY-MM-DD.sql
# 还原数据卷（在容器停止时执行）
docker run --rm -v <项目>_uploads:/data -v "$PWD/backup":/backup alpine sh -c 'rm -rf /data/* && tar xzf /backup/uploads.tgz -C /data'
docker run --rm -v <项目>_apk:/data -v "$PWD/backup":/backup alpine sh -c 'rm -rf /data/* && tar xzf /backup/apk.tgz -C /data'
docker run --rm -v <项目>_milvus_lite_data:/data -v "$PWD/backup":/backup alpine sh -c 'rm -rf /data/* && tar xzf /backup/milvus-lite.tgz -C /data'
docker run --rm -v <项目>_es_data:/data -v "$PWD/backup":/backup alpine sh -c 'rm -rf /data/* && tar xzf /backup/es.tgz -C /data'
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml up -d
```

若只还原了 MySQL 而没有 ES/Milvus 数据，启动后在后台对已发布条目执行“索引重建”，完成 READY 后再激活新版本；不要直接假定旧索引仍然有效。恢复后检查 `/api/v1/status`、管理员登录、作品原图、APK 下载和一次真实 RAG 检索，并恢复索引队列。ES 数据卷不可静默删除，只有在资源实测或重建计划明确时才可重建。

