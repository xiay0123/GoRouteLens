# Go HTTP Endpoints

一款 GoLand 插件，自动识别 Go 项目中的 HTTP 端点，提供可视化浏览、快速导航和请求调试功能。

## 功能特性

### 端点自动识别

自动扫描 Go 源码，识别以下框架的路由注册：

- **标准库 net/http** — `http.HandleFunc`、`http.Handle`
- **Gin** — `router.GET`、`router.POST` 等
- **Echo** — `e.GET`、`e.POST` 等
- **Swagger 注解** — `@Router`、`@Summary`

### 端点浏览器

右侧 Tool Window 展示项目中所有 HTTP 端点，按框架分组，支持：

- 按路径关键词搜索
- 按框架（Standard HTTP / Gin / Echo / Swagger）过滤
- 按请求方法（GET / POST / PUT / PATCH / DELETE / Others）过滤
- 一键展开/收起全部节点

### 行标记导航

在路由注册代码的行号旁显示 HTTP 方法图标，鼠标悬停可查看端点信息，点击即可跳转到对应的处理函数。

### 请求调试

选中端点后可在面板内直接发送 HTTP 请求：

- 自动填充请求方法、路径、参数
- 支持自定义请求头和请求体
- 响应自动格式化 JSON
- 显示状态码和耗时

### 元数据展示

自动解析并展示端点的详细信息：

- 路径参数（Path Params）
- 查询参数（Query Params）
- 表单参数（Form Params）
- 请求体示例（Request Body）
- Swagger 描述

## 安装

1. 下载最新的插件包（`go-http-endpoints-1.0.0.zip`）
2. GoLand → Settings → Plugins → ⚙️ → Install Plugin from Disk...
3. 重启 IDE

## 开发构建

```bash
./gradlew buildPlugin
```

构建产物位于 `build/distributions/` 目录。

## 环境要求

- GoLand 2026.1+
- JDK 21+

## 技术栈

- Kotlin 2.2.0
- IntelliJ Platform Plugin SDK 2.5.0
- Go Plugin PSI API
