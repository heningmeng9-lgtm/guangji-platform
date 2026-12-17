# 光迹 Light Trail · AI 摄影平台

**[使用光迹](https://stellvin.xyz/) · [找拍法](https://stellvin.xyz/styles) · [拍摄助手](https://stellvin.xyz/assistant) · [源码导航](#源码导航) · [部署](#部署)**

光迹帮助拍摄者和出镜者一起完成一张照片。比如在咖啡馆拍朋友，可以先在「找拍法」里打开「靠窗端杯望街景」，看看人坐在哪里、手里的杯子怎么放、相机从哪个角度拍。登录后点「按这个拍」，就能带着这套提示进入相机。

这个仓库提供线上版本的 Vue 前端、Spring Boot 后端、Python 检索服务和 Docker Compose 部署配置。生产发布包对应源码版本 `39ffc0c`。

## 源码导航

| 功能 | 前端入口 | 服务端实现 |
| --- | --- | --- |
| 找拍法 | [场景筛选](frontend/src/pages/StyleLibraryPage.vue) · [拍法详情](frontend/src/pages/StyleDetailPage.vue) | [拍法查询与发布](backend/src/main/java/cn/guangji/product/StyleController.java) |
| 灵感本 | [记录图片、文字与链接](frontend/src/pages/InspirationPage.vue) | [个人灵感](backend/src/main/java/cn/guangji/product/InspirationController.java) · [主题管理](backend/src/main/java/cn/guangji/product/InspirationThemeController.java) |
| 我的拍法 | [编辑草稿](frontend/src/pages/MethodComposePage.vue) · [查看历史版本](frontend/src/pages/MyMethodDetailPage.vue) | [整理任务](backend/src/main/java/cn/guangji/product/MethodComposeTaskService.java) · [版本管理](backend/src/main/java/cn/guangji/product/PersonalMethodController.java) |
| 拍摄助手 | [问答与拍摄规划](frontend/src/pages/AssistantPage.vue) | [会话与知识引用](backend/src/main/java/cn/guangji/product/PhotoAssistantController.java) · [模型调用](backend/src/main/java/cn/guangji/credits/SpringAiGateway.java) |
| 相机跟拍 | [相机页面](frontend/src/pages/CameraPage.vue) · [构图判断](frontend/src/vision/composition-quality.ts) | [拍摄会话](backend/src/main/java/cn/guangji/product/CameraSessionController.java) · [画面分析](backend/src/main/java/cn/guangji/product/CameraCompositionController.java) |
| 作品与记录 | [作品](frontend/src/pages/WorksPage.vue) · [AI 记录](frontend/src/pages/AiHistoryPage.vue) | [作品保存](backend/src/main/java/cn/guangji/product/WorkController.java) · [任务与额度结算](backend/src/main/java/cn/guangji/credits/AiTaskService.java) |

## 线上产品

| [光迹首页](https://stellvin.xyz/) | [公开拍法库](https://stellvin.xyz/styles) |
| :---: | :---: |
| [![光迹首页，记录灵感、找拍法和直接拍照](docs/media/production-home.jpg)](docs/media/production-home.jpg) | [![线上拍法库，按场景、人物和光线筛选拍法](docs/media/production-styles.jpg)](docs/media/production-styles.jpg) |

截图来自光迹线上站点。访客可以浏览公开拍法。灵感本、个人拍法和作品需要登录，相机需要浏览器授权。

## 从一条灵感到相机跟拍

1. **选取灵感。** 在[灵感本](https://stellvin.xyz/inspirations)选择 1 到 10 条记录，点击「整理成拍法」。服务端根据所选内容生成草稿，分别给出出镜动作、拍摄位置和推荐画面。用户可以修改标题和画面目标，再决定是否保存。
2. **选定版本。** 打开[我的拍法](https://stellvin.xyz/my-methods)，选择需要的版本和方案。创建拍摄会话时，[参考内容服务](backend/src/main/java/cn/guangji/product/CameraReferenceService.java)读取相应内容，供本次跟拍使用。
3. **调整构图。** 开启 AI 辅助后，前端把当前取景区域缩放为最长边不超过 720 像素的 JPEG。后端校验会话归属、画面编号和文件大小，再提交分析任务。前端根据返回的目标框、画面偏移和稳定时间更新提示，由拍摄者按下快门。

[取景坐标换算](frontend/src/vision/camera-frame.ts) · [镜头移动估计](frontend/src/vision/camera-motion.ts) · [构图状态与稳定阈值](frontend/src/vision/composition-quality.ts)

## 拍摄助手如何引用摄影知识

用户问「阴天在咖啡馆窗边拍人像，怎样不显灰？」时，登录会话会发起知识检索。Java 服务核对命中文档的发布状态，再把可用片段交给模型生成建议。用户可以从回答里查看引用，继续追问或选取拍摄方案。

- [知识索引](ai-service/app/knowledge_index.py)负责文本分块、向量化和索引更新。
- [Milvus](ai-service/app/milvus_search.py)按语义召回片段，[Elasticsearch](ai-service/app/es_search.py)用 BM25 匹配关键词。[FastAPI 检索接口](ai-service/app/main.py)用 RRF 合并两路排名。重排服务不可用时保留融合结果，并记录降级状态。
- [Java 检索服务](backend/src/main/java/cn/guangji/knowledge/KnowledgeIndexService.java)衔接业务知识库和检索服务。[AI 任务服务](backend/src/main/java/cn/guangji/credits/AiTaskService.java)处理重复请求、额度预留、结算和超时释放。

## 部署

[Vue 3 + TypeScript](frontend/package.json) 由 Nginx 提供页面，[反向代理](frontend/nginx.conf)将 `/api/` 请求交给 [Java 17 + Spring Boot](backend/pom.xml)。业务数据保存在 MySQL，表结构由 [Flyway](backend/src/main/resources/db/migration) 管理。[Python 服务](ai-service/requirements.txt)处理图像预处理和知识检索。

以下命令适用于新的独立环境。准备 Docker Compose v2，在包含 `frontend`、`backend` 和 `ai-service` 的目录执行。

```bash
cp -n deploy/.env.production.example .env
```

编辑 `.env`，替换数据库密码、服务间令牌、模型密钥和初始账号密码，按实际开通的模型填写各项模型名称。需要邮件验证时配置 SMTP。请将真实配置和用户数据保留在部署环境。

```bash
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml config --quiet
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml up -d --build
docker compose --env-file .env -f deploy/docker-compose.production.2c2g.yml ps
curl -fsS http://127.0.0.1:8080/api/v1/status
```

[单机部署配置](deploy/docker-compose.production.2c2g.yml)使用持久化的 Milvus Lite 和本地图片卷，默认入口为 `127.0.0.1:8080`。首次初始化后按[部署说明](deploy/2C2G-server.md)清除一次性账号配置。对外提供相机功能时使用 HTTPS。

[生产环境变量模板](deploy/.env.production.example) · [另一套生产部署配置](deploy/docker-compose.production.yml) · [服务状态接口](backend/src/main/java/cn/guangji/StatusController.java)
