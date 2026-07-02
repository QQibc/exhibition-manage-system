# 1G 服务器轻量化部署方案

## 内存优化策略

### 1. Spring Boot JVM 参数优化

创建启动脚本 `start.sh`：

```bash
#!/bin/bash
nohup java \
  -Xms256m \
  -Xmx400m \
  -XX:MetaspaceSize=128m \
  -XX:MaxMetaspaceSize=256m \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -XX:+HeapDumpOnOutOfMemoryError \
  -Dspring.profiles.active=prod \
  -jar enterprise-exhibition-system-backend.jar \
  > app.log 2>&1 &

echo $! > app.pid
echo "应用已启动，PID: $(cat app.pid)"
```

**参数说明**：
- `-Xms256m`：初始堆内存 256MB
- `-Xmx400m`：最大堆内存 400MB（关键：不要超过 512MB）
- `-XX:MetaspaceSize=128m`：元空间初始大小
- `-XX:MaxMetaspaceSize=256m`：元空间最大 256MB
- `-XX:+UseG1GC`：使用 G1 垃圾回收器，适合小内存
- `-XX:MaxGCPauseMillis=200`：最大 GC 停顿时间 200ms

### 2. MySQL 优化配置

编辑 `/etc/mysql/mysql.conf.d/mysqld.cnf`：

```ini
[mysqld]
# 基础配置
port = 3306
datadir = /var/lib/mysql
socket = /var/run/mysqld/mysqld.sock

# 内存优化（关键）
innodb_buffer_pool_size = 128M      # InnoDB 缓冲池，最重要的参数
innodb_log_file_size = 32M
innodb_log_buffer_size = 8M
key_buffer_size = 16M
max_connections = 50                 # 限制最大连接数
thread_cache_size = 8
query_cache_size = 0                 # 关闭查询缓存（MySQL 8.0 已废弃）
table_open_cache = 64
tmp_table_size = 16M
max_heap_table_size = 16M

# 性能优化
innodb_flush_log_at_trx_commit = 2  # 降低磁盘 I/O，提升性能
innodb_flush_method = O_DIRECT
innodb_file_per_table = 1

# 字符集
character-set-server = utf8mb4
collation-server = utf8mb4_unicode_ci
```

重启 MySQL：
```bash
sudo systemctl restart mysql
```

### 3. Nginx 优化配置

编辑 `/etc/nginx/nginx.conf`：

```nginx
user www-data;
worker_processes 1;  # 1G 服务器只用 1 个工作进程
pid /run/nginx.pid;

events {
    worker_connections 512;  # 降低连接数
    use epoll;
}

http {
    # 基础配置
    sendfile on;
    tcp_nopush on;
    tcp_nodelay on;
    keepalive_timeout 30;  # 降低超时时间
    types_hash_max_size 2048;
    client_max_body_size 10M;  # 限制上传文件大小

    # Gzip 压缩（重要：减少带宽和内存占用）
    gzip on;
    gzip_vary on;
    gzip_min_length 1024;
    gzip_comp_level 5;
    gzip_types text/plain text/css application/json application/javascript text/xml application/xml application/xml+rss text/javascript;

    # 缓存配置
    open_file_cache max=1000 inactive=20s;
    open_file_cache_valid 30s;
    open_file_cache_min_uses 2;

    include /etc/nginx/mime.types;
    default_type application/octet-stream;

    # 日志配置（可选：关闭访问日志节省 I/O）
    access_log /var/log/nginx/access.log;
    error_log /var/log/nginx/error.log;

    include /etc/nginx/conf.d/*.conf;
    include /etc/nginx/sites-enabled/*;
}
```

### 4. 前端打包优化

在 `vue-pure-admin` 项目中优化打包配置：

编辑 `vite.config.ts`：

```typescript
export default defineConfig({
  build: {
    // 代码分割
    rollupOptions: {
      output: {
        manualChunks: {
          'element-plus': ['element-plus'],
          'echarts': ['echarts']
        }
      }
    },
    // 压缩配置
    minify: 'terser',
    terserOptions: {
      compress: {
        drop_console: true,  // 移除 console
        drop_debugger: true
      }
    },
    // 关闭 source map（生产环境）
    sourcemap: false,
    // 设置 chunk 大小警告限制
    chunkSizeWarningLimit: 1000
  }
});
```

打包后启用 Brotli 压缩：

```bash
# 安装 brotli
sudo apt-get install brotli

# 压缩 dist 目录
cd dist
find . -type f \( -name '*.js' -o -name '*.css' -o -name '*.html' \) -exec brotli {} \;
```

在 Nginx 中启用 Brotli：

```nginx
# 需要安装 nginx-module-brotli
brotli on;
brotli_comp_level 6;
brotli_types text/plain text/css application/json application/javascript text/xml application/xml application/xml+rss text/javascript;
```

## 部署流程

### 1. 服务器初始化

```bash
# 更新系统
sudo apt update && sudo apt upgrade -y

# 安装必要软件
sudo apt install -y nginx mysql-server openjdk-17-jre-headless

# 配置防火墙
sudo ufw allow 22    # SSH
sudo ufw allow 80    # HTTP
sudo ufw allow 443   # HTTPS（如果需要）
sudo ufw enable
```

### 2. 数据库初始化

```bash
# 登录 MySQL
sudo mysql

# 创建数据库和用户
CREATE DATABASE exhibition_system CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'springboot_user'@'localhost' IDENTIFIED BY 'springboot123';
GRANT ALL PRIVILEGES ON exhibition_system.* TO 'springboot_user'@'localhost';
FLUSH PRIVILEGES;
EXIT;

# 导入演示数据
mysql -u springboot_user -p exhibition_system < demo-data-final.sql
```

### 3. 后端部署

```bash
# 创建应用目录
sudo mkdir -p /opt/exhibition-system
sudo chown $USER:$USER /opt/exhibition-system

# 上传 jar 包（使用 SFTP）
# 本地执行：
scp target/enterprise-exhibition-system-backend-0.0.1-SNAPSHOT.jar user@server:/opt/exhibition-system/

# 服务器上创建启动脚本
cd /opt/exhibition-system
cat > start.sh << 'EOF'
#!/bin/bash
nohup java \
  -Xms256m \
  -Xmx400m \
  -XX:MetaspaceSize=128m \
  -XX:MaxMetaspaceSize=256m \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -jar enterprise-exhibition-system-backend-0.0.1-SNAPSHOT.jar \
  > app.log 2>&1 &
echo $! > app.pid
EOF

chmod +x start.sh

# 启动应用
./start.sh

# 查看日志
tail -f app.log
```

### 4. 前端部署

```bash
# 创建前端目录
sudo mkdir -p /var/www/exhibition-system
sudo chown www-data:www-data /var/www/exhibition-system

# 上传 dist 目录（使用 SFTP）
# 本地执行：
scp -r dist/* user@server:/tmp/dist/
# 服务器执行：
sudo mv /tmp/dist/* /var/www/exhibition-system/
```

### 5. Nginx 配置

```bash
# 创建配置文件
sudo nano /etc/nginx/sites-available/exhibition-system

# 粘贴以下内容：
server {
    listen 80;
    server_name your-domain.com;  # 替换为你的域名或 IP

    root /var/www/exhibition-system;
    index index.html;

    # 前端路由 History 模式支持
    location / {
        try_files $uri $uri/ /index.html;
    }

    # 后端 API 反向代理
    location /api/ {
        proxy_pass http://localhost:8080/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        
        # 超时设置
        proxy_connect_timeout 30s;
        proxy_send_timeout 30s;
        proxy_read_timeout 30s;
    }

    # Gzip 压缩
    gzip on;
    gzip_types text/plain text/css application/json application/javascript text/xml application/xml application/xml+rss text/javascript;
    gzip_vary on;
}

# 启用配置
sudo ln -s /etc/nginx/sites-available/exhibition-system /etc/nginx/sites-enabled/
sudo nginx -t
sudo systemctl restart nginx
```

## 监控与维护

### 查看内存使用情况

```bash
# 查看总体内存使用
free -h

# 查看各进程内存占用
ps aux --sort=-%mem | head -10

# 查看 Java 进程详细内存
jstat -gc $(cat /opt/exhibition-system/app.pid)
```

### 应用管理脚本

创建 `manage.sh`：

```bash
#!/bin/bash

case "$1" in
  start)
    cd /opt/exhibition-system
    ./start.sh
    ;;
  stop)
    if [ -f /opt/exhibition-system/app.pid ]; then
      kill $(cat /opt/exhibition-system/app.pid)
      rm /opt/exhibition-system/app.pid
      echo "应用已停止"
    else
      echo "应用未运行"
    fi
    ;;
  restart)
    $0 stop
    sleep 2
    $0 start
    ;;
  status)
    if [ -f /opt/exhibition-system/app.pid ]; then
      PID=$(cat /opt/exhibition-system/app.pid)
      if ps -p $PID > /dev/null; then
        echo "应用运行中，PID: $PID"
      else
        echo "PID 文件存在但进程不存在"
      fi
    else
      echo "应用未运行"
    fi
    ;;
  log)
    tail -f /opt/exhibition-system/app.log
    ;;
  *)
    echo "用法: $0 {start|stop|restart|status|log}"
    exit 1
    ;;
esac
```

## 常见问题

### 1. 内存不足导致 OOM

**现象**：应用启动后不久就崩溃，日志显示 `OutOfMemoryError`

**解决**：
```bash
# 降低最大堆内存
java -Xms128m -Xmx256m -jar app.jar
```

### 2. MySQL 占用内存过高

**解决**：
```bash
# 进一步降低 InnoDB 缓冲池
innodb_buffer_pool_size = 64M
```

### 3. Swap 使用率过高

**解决**：
```bash
# 调整 swappiness（降低 swap 使用倾向）
sudo sysctl vm.swappiness=10
echo "vm.swappiness=10" | sudo tee -a /etc/sysctl.conf
```

## 性能优化建议

1. **启用 HTTP/2**（如果有 HTTPS）
2. **配置 CDN**（静态资源托管到 CDN）
3. **数据库连接池优化**（Spring Boot 默认 HikariCP 已经很好）
4. **定期清理日志**（避免磁盘占满）
5. **考虑升级到 2G 服务器**（如果预算允许）

## 最低配置建议

如果 1G 内存实在吃紧，可以考虑：
- **前端托管到免费 CDN**（Vercel、Netlify）
- **数据库使用云数据库**（阿里云 RDS、腾讯云 MySQL）
- **只在服务器上跑 Spring Boot**（内存可以给到 700MB）
