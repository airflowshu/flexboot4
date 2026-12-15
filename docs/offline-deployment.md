# Linux 离线一键部署与运维指南

面向纯内网、无外网访问能力的 Linux 服务器交付场景，FlexBoot4 提供完整的 **离线打包 + 最大磁盘自动落盘（含 Docker 存储迁移）+ 小白一键安装 + 增量平滑升级 + 秒级回滚与日常备份** 自动化体系（脚本位于工作区根目录 `scripts/offline/`）。

## 架构设计原则

1. **三层解耦打包（首次全量 + 后续增量）**：
   - **离线运行环境层（`runtime/`）**：采用 Docker 官方静态二进制包 + Compose v2 插件 + `systemd` 服务单元，绕开不同 Linux 发行版（Ubuntu / Debian / CentOS / Rocky / openEuler / 银河麒麟）的 `apt`/`yum` 离线依赖地狱。
   - **基础中间件层（`infra-images.tar.gz`）**：PostgreSQL、Redis、MinIO，仅在首次交付全量包（`--mode full`）中包含，日常业务发版无需重复搬运。
   - **业务应用层（`app-images.tar.gz`）**：`flexboot4-backend:<version>` + `flexboot4-frontend:<version>`，锁定具体语义化版本号（禁止 `latest`），后续迭代仅下发约 150 MB 的增量升级包（`--mode patch`）。
2. **最大可用磁盘统一落盘**：
   - 部署脚本自动扫描宿主机本地可写分区，默认将 **Docker `data-root`、数据库、Redis、MinIO、CMS 模板与静态站、历史备份** 全部收口在可用空间最大的磁盘分区下，彻底避免默认 `/var/lib/docker` 占满小根分区的问题。
3. **文件预览轻量化优先 + `kkFileView` 按需免重编切换**：
   - 前端默认内置纯离线 **`@file-viewer/vue3` + `@file-viewer/preset-standard`**（离线 Worker / WASM / 中文 CJK 字体随前端打包至 `/file-viewer/`，约 14 MB，零外网请求，无需部署大镜像）。
   - 若项目需要更通用的旧版/专业文档渲染能力，可通过 `--with-kkfileview` 按需附带 `kkFileView` 镜像（约 1.2~2 GB）；前端 Nginx 容器内置启动脚本 `/docker-entrypoint.d/40-flexboot4-runtime-config.sh` 动态写入 `/runtime-config.js`，**只需修改 `.env` 重启容器即可切换预览引擎，无需重编前端镜像**。

---

## 交付包与宿主机目录结构

### 1. 离线交付压缩包内容

```text
flexboot4-full-v1.0.0-admin-cms-linux-amd64/
├── VERSION                          # 版本号、模块清单、CPU 架构、构建时间
├── SHA256SUMS                       # 全量文件 SHA256 完整性校验清单
├── README-OFFLINE.txt               # 现场运维速查说明
├── docker-compose.offline.yml       # 纯 image 编排（无 build 段，宿主机目录挂载）
├── .env.example                     # 环境配置模板
├── runtime/                         # [可选 --with-runtime] 离线 Docker 静态运行环境
│   ├── docker.tgz                   # Docker 静态二进制包
│   ├── docker-compose               # Compose v2 CLI 插件
│   └── systemd/
│       ├── containerd.service
│       └── docker.service
├── images/                          # 分层镜像压缩包
│   ├── infra-images.tar.gz          # [full 模式] postgres + redis + minio
│   ├── app-images.tar.gz            # [full/patch] flexboot4-backend + flexboot4-frontend
│   └── kkfileview-image.tar.gz      # [可选 --with-kkfileview] keking/kkfileview
└── scripts/
    ├── common.sh                    # 磁盘探测、daemon.json/.env 无损合并等公共库
    ├── install.sh                   # 一键离线安装
    ├── upgrade.sh                   # 一键平滑升级（自动备份）
    ├── rollback.sh                  # 一键回滚
    ├── backup.sh                    # 数据备份与过期清理
    └── status.sh                    # 状态巡检与脱敏排障诊断包
```

### 2. 安装完成后的宿主机统一目录

默认落在探测到的最大可用磁盘分区下（例如 `/data/flexboot4`，若 `/` 本身最大则默认 `/opt/flexboot4`），路径会登记至 `/etc/flexboot4/install.env` 供后续运维脚本自动识别：

```text
<INSTALL_DIR>/
├── docker-data/                     # Docker daemon data-root（写入 /etc/docker/daemon.json）
├── app/
│   ├── VERSION                      # 当前生效版本信息
│   ├── docker-compose.offline.yml   # 当前生效编排文件
│   ├── .env                         # 生产环境配置（权限 600，含自动生成的随机强密钥）
│   ├── scripts/                     # 运维脚本副本
│   └── data/                        # 宿主机持久化目录（升级不覆盖）
│       ├── postgres/                # PostgreSQL 数据文件
│       ├── redis/                   # Redis AOF 持久化数据
│       ├── minio/                   # MinIO 私有桶 + 公开桶数据
│       └── backend/
│           ├── files/               # 本地磁盘文件存储（FLEXBOOT4_FILE_STORAGE_TYPE=local 时）
│           └── cms-pages/
│               ├── templates/       # CMS 多主题模板目录（宿主机可直接覆盖/新增）
│               ├── site-published/  # 发布生效的静态站点
│               └── site-packages/   # 历史发布 ZIP 归档
├── backups/                         # 升级前自动数据库备份、定时备份、排障诊断包
└── releases/                        # 历次版本配置与编排快照（含 latest-rollback 软链）
```

---

## 一、研发 / CI 端：一键打包离线交付包

在具备网络（或内网镜像仓库）的打包机上，进入工作区根目录执行 `scripts/offline/pack-release.sh`：

### 1. 首次交付全量包（含离线 Docker 环境）

```bash
./scripts/offline/pack-release.sh \
  --version v1.0.0 \
  --modules admin,cms \
  --arch amd64 \
  --mode full \
  --with-runtime
```

> 国内环境加速下载 Docker 静态包，可指定镜像源环境变量，或通过 `--runtime-dir` 直接指向已提前下载好的目录（需含 `docker-*.tgz` 与 `docker-compose-linux-*`）：
>
> ```bash
> DOCKER_DOWNLOAD_BASE=https://mirrors.aliyun.com/docker-ce/linux/static/stable \
>   ./scripts/offline/pack-release.sh --version v1.0.0 --modules admin,cms --mode full --with-runtime
> ```

### 2. 按需附带 `kkFileView` 大镜像

```bash
./scripts/offline/pack-release.sh \
  --version v1.0.0 \
  --modules admin,cms \
  --arch amd64 \
  --mode full \
  --with-runtime \
  --with-kkfileview
```

### 3. 后续迭代增量升级包（轻量 `patch` 模式）

仅构建并导出新版本 `backend` + `frontend` 镜像与升级脚本（约 150 MB）：

```bash
./scripts/offline/pack-release.sh \
  --version v1.0.1 \
  --modules admin,cms \
  --arch amd64 \
  --mode patch
```

### 4. `pack-release.sh` 常用参数一览

| 参数 | 说明 | 默认值 |
| --- | --- | --- |
| `--version <vX.Y.Z>` | 语义化版本号（必填，禁止使用 `latest`） | 无 |
| `--modules <list>` | 通过 `FLEXBOOT4_MODULES` 联动裁剪前后端模块 | `admin,cms` |
| `--arch <amd64\|arm64>` | 目标服务器 CPU 架构（跨架构自动调用 `docker buildx`） | 当前宿主机架构 |
| `--mode <full\|patch>` | `full` 全量包 / `patch` 增量升级包 | `full` |
| `--with-runtime` | 自动下载并内置静态离线 Docker 与 Compose v2 二进制 | 关闭 |
| `--runtime-dir <dir>` | 使用本地目录预置的离线 Docker 静态二进制包 | 空 |
| `--with-kkfileview` | 额外拉取并导出 `kkfileview-image.tar.gz` | 关闭 |
| `--skip-build` | 跳过编译，直接导出本机已构建好的业务镜像 | 关闭 |
| `--output-dir <dir>` | 离线交付包输出目录 | `./dist-offline` |

打包完成后会在输出目录生成 `.tar.gz` 交付包及对应的 `.sha256` 校验文件。

---

## 二、现场部署：小白一键安装与磁盘/Docker 迁移

将交付包传输到目标 Linux 服务器后，解压并执行安装脚本：

```bash
# 可选：先校验传输完整性
sha256sum -c flexboot4-full-v1.0.0-admin-cms-linux-amd64.tar.gz.sha256

# 解压并一键安装（交互式引导，全程按回车即可采用推荐默认值）
tar -xzf flexboot4-full-v1.0.0-admin-cms-linux-amd64.tar.gz
cd flexboot4-full-v1.0.0-admin-cms-linux-amd64
sudo ./scripts/install.sh
```

若需要批量自动化无人值守部署：

```bash
sudo ./scripts/install.sh --yes
# 或指定端口、自定义目录与启用 kkFileView：
sudo ./scripts/install.sh --yes --install-dir /data/flexboot4 --port 8080 --with-kkfileview
```

### 1. 最大可用磁盘自动探测机制

`install.sh` 调用 `common.sh` 中的 `list_candidate_mounts()` 与 `detect_largest_mount()` 自动完成磁盘评估：

- 执行 `df -P -B1 -T` 获取所有挂载点的精确字节容量与文件系统类型；
- **文件系统白名单**：仅纳入对 Docker `overlay2` 与数据库安全稳定的本地文件系统（`ext4`、`xfs`、`btrfs`、`ext3`、`zfs`），自动排除 `tmpfs`、`overlay`、`squashfs`、`nfs`、`cifs` 等；
- **安全挂载点过滤**：自动排除 `/boot`、`/dev`、`/proc`、`/sys`、`/run`、`/snap`、`/tmp`、`/var/lib/docker`、`/var/lib/containerd`、只读（`ro`）分区，并对同一底层块设备的多个 bind mount 按最短主路径去重；
- 按可用空间降序输出容量表，并将可用空间最大的分区推荐为默认部署目录（例如 `/data` 最大则推荐 `/data/flexboot4`，仅根分区 `/` 时推荐 `/opt/flexboot4`）；
- 若目标分区可用空间低于 5 GB 会主动预警确认。

### 2. Docker 离线安装与已有 `/var/lib/docker` 安全迁移

脚本自动识别宿主机 Docker 状态并分别处理：

- **场景 A（空白机器未装 Docker）**：
  1. 解压包内 `runtime/docker.tgz` 至 `/usr/local/bin/`，安装 `docker-compose` 插件至 `/usr/local/lib/docker/cli-plugins/`；
  2. 在首次启动 `dockerd` 前写入 `/etc/docker/daemon.json`，将 `data-root` 设为 `<INSTALL_DIR>/docker-data` 并配置容器日志轮转（`max-size: 50m`、`max-file: 3`，防止日志撑爆磁盘）；
  3. 注册并启用 `containerd.service` 与 `docker.service`，Docker 首次启动即直接在大磁盘初始化。
- **场景 B（机器已安装 Docker，且原存储在 `/var/lib/docker` 等小分区）**：
  1. 检测 <code v-pre>docker info --format '{{.DockerRootDir}}'</code> 是否已在目标大分区；若不在则引导迁移（无人值守可通过 `--migrate-docker=auto|yes|no` 控制）；
  2. 备份原 `/etc/docker/daemon.json` 后停止 `docker.socket` 与 `docker.service`；
  3. 使用 `rsync -aHAX --numeric-ids`（无 `rsync` 时降级 `cp -a`）保留权限与扩展属性，将原目录同步至 `<INSTALL_DIR>/docker-data`；
  4. 无损合并更新 `/etc/docker/daemon.json`（保留用户已有的 `registry-mirrors`、`exec-opts` 等配置）；
  5. 重启 `docker.service` 并校验实际 `DockerRootDir`；**若启动失败自动还原旧 `daemon.json` 并拉起原服务**；
  6. 迁移成功后**不自动删除**旧 `/var/lib/docker`，提示确认业务运行稳定后再按需手工清理释放原分区空间。

### 3. 自动安全初始化与验收

- 首次安装自动使用 `openssl rand` 生成 32 字节强随机 `JWT_SECRET`、`FLEXBOOT4_SECURITY_MFA_SECRET_KEY` 及高强度 PostgreSQL / MinIO 密码（权限 `600`）；
- 端口（默认前端 `8080`、后端 `8081`）占用自动检测并支持交互改端口；
- 依次导入镜像包、拉起编排并等待全部服务健康探针变为 `healthy`，最终输出局域网访问入口、默认管理员账号、CMS 静态站地址及常用运维命令。

---

## 三、CMS 静态模板宿主机覆盖与修改方式

离线编排将 `backend` 的 `/data/flexboot4` 绑定挂载至宿主机 `<INSTALL_DIR>/app/data/backend`，CMS 模板与静态站全部直接可见：

- 模板根目录：`<INSTALL_DIR>/app/data/backend/cms-pages/templates/`（内置 `default`、`editorial`、`tech-dark` 三套离线主题）
- 静态站输出：`<INSTALL_DIR>/app/data/backend/cms-pages/site-published/current/`

支持 3 种运维方式：

1. **后台可视化修改（日常微调推荐）**：在管理后台「模板管理」在线编辑、克隆主题、实时多场景预览并发布；改动直接落盘宿主机，升级镜像不会覆盖。
2. **宿主机直接替换 / 新增主题（美工批量定制推荐）**：通过 SFTP/SCP 直接覆盖 `<INSTALL_DIR>/app/data/backend/cms-pages/templates/<theme>/` 内的 `.html` / `.css` / `.js` / `.svg`，或放入包含 `theme.json` 的新主题文件夹。**无需重启后端容器**，刷新后台「模板管理」即可看到新文件并一键发布。
3. **升级后同步新版内置主题**：升级镜像默认保留客户本地模板改动不被覆盖；如需采用新版本内置主题，在后台选中对应内置主题点击「重置内置模板」即可。

---

## 四、版本迭代升级、回滚与日常运维

所有运维脚本均已复制到 `<INSTALL_DIR>/app/scripts/`，并且安装根目录已登记在 `/etc/flexboot4/install.env`，在任意路径执行均可自动定位安装位置。

### 1. 一键平滑增量升级

将新版 `patch`（或 `full`）包拷到服务器后执行：

```bash
sudo /data/flexboot4/app/scripts/upgrade.sh /tmp/flexboot4-patch-v1.0.1-admin-cms-linux-amd64.tar.gz
```

自动执行闭环：
1. 校验 CPU 架构与 `SHA256SUMS` 完整性；
2. **强制升级前备份**：自动执行 `pg_dump` 导出全库快照至 `<INSTALL_DIR>/backups/pre-upgrade-*.sql.gz`，并将旧版 `VERSION`、`.env`、`docker-compose.offline.yml` 归档至 `<INSTALL_DIR>/releases/` 同时更新 `latest-rollback` 软链；
3. 导入新版本镜像包；
4. 无损合并 `.env.example` 新增配置键到现有 `.env`（保留客户密码、端口、域名与全部 `./data/` 数据），更新 `IMAGE_TAG`；
5. 仅滚动重建 `backend` 与 `frontend`（`--no-deps --force-recreate`，PostgreSQL / Redis / MinIO 不断电），后端启动时 Flyway 自动执行增量 SQL；
6. 等待健康探针通过；若失败自动打印最近错误日志与一键回滚指令。

### 2. 一键回滚

```bash
# 仅回切应用版本（回退到最近一次升级前镜像与配置）
sudo /data/flexboot4/app/scripts/rollback.sh

# 若升级已包含不兼容的 Flyway 数据库变更，可同步还原升级前数据库快照
sudo /data/flexboot4/app/scripts/rollback.sh --restore-db
```

### 3. 日常备份与定时任务

```bash
# 手动备份 PostgreSQL + 配置文件 + CMS 模板/静态站与本地文件（默认保留 7 天）
sudo /data/flexboot4/app/scripts/backup.sh

# 数据量可控时，一并归档 MinIO 对象存储数据，保留 14 天
sudo /data/flexboot4/app/scripts/backup.sh --include-minio --keep-days 14
```

加入 `crontab`（每天凌晨 02:30 自动备份）：

```text
30 2 * * * /data/flexboot4/app/scripts/backup.sh --keep-days 14 >> /data/flexboot4/backups/cron-backup.log 2>&1
```

### 4. 状态巡检与导出脱敏排障包

```bash
# 查看当前版本、Docker data-root、最大磁盘占用、容器健康状态与 CMS 模板目录
sudo /data/flexboot4/app/scripts/status.sh

# 导出脱敏诊断包（自动隐藏 SECRET/PASSWORD/KEY/TOKEN，汇总各容器最近 300 行日志与磁盘信息）
sudo /data/flexboot4/app/scripts/status.sh --diag
```

### 5. 事后免重编开关 `kkFileView`

若首次安装仅启用了默认轻量化 `file-viewer`，后续业务提出需要 `kkFileView` 通用文档转换：

1. 在目标机导入 `kkfileview-image.tar.gz`：`gzip -dc kkfileview-image.tar.gz | sudo docker load`
2. 编辑 `<INSTALL_DIR>/app/.env`：
   ```dotenv
   # auto = 默认切至 kkFileView；file-viewer = 默认仍用轻量化弹窗并在右上角提供「kkFileView 打开」
   FILE_PREVIEW_MODE=auto
   FILE_PREVIEW_URL=/kkfileview/onlinePreview
   FILE_PREVIEW_SOURCE_BASE=http://backend:8080
   ```
3. 拉起 `kkfileview` 并重建 `frontend` 以刷新 `/runtime-config.js`（无需重编镜像）：
   ```bash
   cd /data/flexboot4/app
   sudo docker compose --env-file .env -f docker-compose.offline.yml --profile kkfileview up -d --force-recreate frontend kkfileview
   ```

---

## 五、常见问题排查

| 现象 | 排查与处理方式 |
| --- | --- |
| 迁移 Docker 后 `DockerRootDir` 仍显示 `/var/lib/docker` | 检查 `/lib/systemd/system/docker.service` 或 `/etc/systemd/system/docker.service.d/` 中 `ExecStart` 是否硬编码了 `--data-root` 或 `-g` 参数；移除后执行 `systemctl daemon-reload && systemctl restart docker` |
| 提示 `CPU 架构不匹配` | 在 ARM64（如鲲鹏/飞腾）服务器上必须使用 `--arch arm64` 打出的交付包，不能混用 `amd64` 包 |
| 安装提示 `8080` 端口被占用 | 在交互提示中直接输入空闲端口（或传 `--port 18080`），安装脚本会自动写入 `.env` |
| 离线内网无法打开 PDF/Office 预览 | 确认前端 Nginx 已保留 `location ^~ /file-viewer/` 与 `application/wasm wasm` MIME 配置，打开浏览器 F12 检查 `/file-viewer/vendor/...` 是否全部返回 `200`（零外网请求） |
| 升级后想查看回滚快照清单 | 执行 `ls -la <INSTALL_DIR>/releases/`，可用 `rollback.sh --snapshot <快照目录>` 指定任意历史快照回滚 |
